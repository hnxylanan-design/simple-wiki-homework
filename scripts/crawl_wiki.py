"""从中文维基百科提取课程演示词条，生成可重复导入的 MySQL 脚本。"""

import argparse
import json
import os
from pathlib import Path
import re
import ssl
import subprocess
import time
from urllib.error import HTTPError
from urllib.parse import urlencode, urlsplit
from urllib.request import Request, urlopen


API = "https://zh.wikipedia.org/w/api.php"
OUTPUT = Path(__file__).resolve().parents[1] / "database" / "007_crawled_articles.sql"
TOPICS = {
    1: ("细胞学说", "DNA", "生态学", "生物进化"),
    2: ("相对论", "量子力学", "黑洞", "万有引力定律"),
    3: ("人工智能", "机器学习", "计算机网络", "关系型数据库", "操作系统"),
    4: ("丝绸之路", "活字印刷术", "造纸术", "四大发明"),
    5: ("百科全书",),
}


def ssl_context():
    defaults = ssl.get_default_verify_paths()
    if defaults.cafile or defaults.capath:
        return ssl.create_default_context()
    for candidate in ("/etc/ssl/cert.pem", "/etc/ssl/certs/ca-certificates.crt"):
        if Path(candidate).is_file():
            return ssl.create_default_context(cafile=candidate)
    return ssl.create_default_context()


SSL_CONTEXT = ssl_context()


def fetch_page(title):
    params = {
        "action": "query", "prop": "extracts|info", "inprop": "url",
        "explaintext": 1, "exsectionformat": "plain", "variant": "zh-cn",
        "format": "json", "formatversion": 2, "redirects": 1, "converttitles": 1,
        "titles": title, "maxlag": 5,
    }
    request = Request(API + "?" + urlencode(params), headers={
        "User-Agent": "SimpleWikiHomework/1.0 (https://github.com/hnxylanan-design/simple-wiki-homework)",
        "Accept": "application/json",
    })
    for attempt in range(4):
        try:
            with urlopen(request, timeout=30, context=SSL_CONTEXT) as response:
                payload = json.load(response)
            break
        except HTTPError as exc:
            if exc.code in (429, 503) and attempt < 3:
                retry_after = exc.headers.get("Retry-After") if exc.headers else None
                wait_seconds = min(30.0, float(retry_after)) if retry_after and retry_after.isdigit() else (3.0 * (attempt + 1))
                time.sleep(wait_seconds)
                continue
            raise
    if "error" in payload:
        raise ValueError(payload["error"].get("info", "维基接口报告错误"))
    pages = payload.get("query", {}).get("pages", [])
    if not pages or pages[0].get("missing") or not pages[0].get("pageid"):
        raise ValueError("未找到词条")
    return pages[0]


def excerpt(text):
    paragraphs = [line.strip() for line in text.splitlines() if line.strip()]
    kept = []
    length = 0
    for paragraph in paragraphs:
        addition = len(paragraph) + (2 if kept else 0)
        if length + addition > 6000:
            break
        kept.append(paragraph)
        length += addition
    if not kept:
        raise ValueError("没有可在 6000 字内完整保留的导言段落")
    return kept[0][:400], "\n\n".join(kept)


def literal(text):
    # 导入脚本显式使用 NO_BACKSLASH_ESCAPES，反斜杠按原文保存。
    return "'" + text.replace("'", "''") + "'"


def insert_statement(title, category_id, page):
    slug = "wiki-" + str(int(page["pageid"]))
    source = page.get("fullurl", "")
    url = urlsplit(source)
    if url.scheme != "https" or url.hostname != "zh.wikipedia.org" or len(source) > 500:
        raise ValueError("原文链接无效或超出字段长度")
    text = re.sub(r"[\x00-\x08\x0b\x0c\x0e-\x1f\x7f]", "", page.get("extract", ""))
    summary, body = excerpt(text)
    # 用预设简体题名展示，重定向后的文章编号和出处取自维基。
    return (
        "INSERT INTO articles (slug, title, summary, body, source_url, category_id, status,\n"
        "    author_username, author_name, reviewer_username, reviewer_name, reviewed_at)\n"
        f"SELECT {literal(slug)}, {literal(title)}, {literal(summary)}, {literal(body)},\n"
        f"    {literal(source)}, {category_id}, 'PUBLISHED', 'crawler', '维基百科采集', "
        "'reviewer01', '内容审核01', NOW()\n"
        f"WHERE NOT EXISTS (SELECT 1 FROM articles WHERE slug = {literal(slug)} OR title = {literal(title)});\n"
    )


def generate():
    statements = []
    for category_id, titles in TOPICS.items():
        for title in titles:
            if statements:
                time.sleep(1.5)
            try:
                statements.append(insert_statement(title, category_id, fetch_page(title)))
            except (ValueError, OSError) as exc:
                raise ValueError(f"采集《{title}》失败：{exc}") from exc
    header = (
        "-- 中文维基百科贡献者撰写，已节选并整理段落。各词条原文及贡献历史见 source_url。\n"
        "-- CC BY-SA 4.0：https://creativecommons.org/licenses/by-sa/4.0/\n"
        "USE simple_wiki;\nSET NAMES utf8mb4;\nSET @previous_sql_mode = @@SESSION.sql_mode;\n"
        "SET SESSION sql_mode = CONCAT_WS(',', NULLIF(@@SESSION.sql_mode, ''), 'NO_BACKSLASH_ESCAPES');\n"
        "START TRANSACTION;\n\n"
    )
    staging = OUTPUT.with_suffix(f".{os.getpid()}.tmp")
    try:
        staging.write_text(header + "\n".join(statements) +
                           "\nCOMMIT;\nSET SESSION sql_mode = @previous_sql_mode;\n", encoding="utf-8")
        staging.replace(OUTPUT)
    finally:
        if staging.exists():
            staging.unlink()
    print(f"已生成 {len(statements)} 条词条的导入语句：{OUTPUT}")


def import_database():
    env = os.environ.copy()
    env["MYSQL_PWD"] = env.pop("WIKI_DB_PASSWORD")
    command = [
        "mysql", "--protocol=TCP", "--default-character-set=utf8mb4", "--binary-mode",
        "--host", env.get("WIKI_DB_HOST", "127.0.0.1"), "--port", env.get("WIKI_DB_PORT", "3306"),
        "--user", env.get("WIKI_DB_USER", "wiki"), "--database", "simple_wiki",
    ]
    with OUTPUT.open("rb") as sql:
        subprocess.run(command, stdin=sql, env=env, check=True)
    print("数据库导入完成。")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--import-db", action="store_true", help="生成 SQL 后调用本机 mysql 导入")
    args = parser.parse_args()
    if args.import_db and not os.environ.get("WIKI_DB_PASSWORD"):
        parser.error("--import-db 需要环境变量 WIKI_DB_PASSWORD")
    try:
        generate()
        if args.import_db:
            import_database()
    except (OSError, ValueError, subprocess.CalledProcessError) as exc:
        parser.exit(1, f"{exc}\n")


if __name__ == "__main__":
    main()
