"""在隔离演示库验证搜索、分页、测评、举报、权限与注销契约。"""
import argparse
import os
import uuid
from concurrent.futures import ThreadPoolExecutor
from threading import Barrier
from urllib.parse import urlencode

from seed_rich_demo import APPLICATIONS, ARTICLES, GROUPS, answer_sheet, grade, rows
from verify_workflows import Client, query


PASSWORD = "SecurityFixture2026!"


def post(client, path):
    return client.call(path, method="POST")


def credentials(name):
    return {"username": name, "email": name + "@security.example.test", "password": PASSWORD}


def register(origin, name):
    client = Client(origin)
    assert client.call("/api/auth/register", credentials(name), status=201)["role"] == "USER"
    return client


def expect_page_error(client, path, **params):
    client.call(f"{path}?{urlencode(params)}", status=400)


def search_checks(guest, editor, reviewer, admin, marker):
    categories = guest.call("/api/categories")
    category_id = categories[0]["id"]

    def fields(title, body="边界验证正文"):
        return {"title": title, "categoryId": category_id, "summary": "边界验证摘要", "body": body}

    def submit(title, body="边界验证正文", approve=False):
        item = editor.call(ARTICLES, fields(title, body), status=201)
        if approve:
            post(reviewer, f"{ARTICLES}/{item['id']}/approve")
        return item["id"]

    term = marker + "正文标记"
    target = submit(marker + "公开主词条", "## 主题\n\n" + "背景说明。" * 20 + term + " 观察结论。" * 30, True)
    target_path = f"{ARTICLES}/{target}"
    literal_ids = {}
    for index, char in enumerate("%_!"):
        token = marker + char + "符号"
        literal_ids[char] = submit(token, approve=True)
        submit(marker + str(index) + "符号", approve=True)
        hits = query(guest, ARTICLES + "/page", q=token)["records"]
        assert [row["id"] for row in hits] == [literal_ids[char]], hits
        own_hits = query(editor, ARTICLES + "/mine", q=token)["records"]
        assert [row["id"] for row in own_hits] == [literal_ids[char]], own_hits
        review_hits = query(reviewer, ARTICLES + "/review", q=token)["records"]
        assert [row["id"] for row in review_hits] == [literal_ids[char]], review_hits
    baseline = query(guest, ARTICLES + "/page", size=1)["total"]
    for char, item in literal_ids.items():
        results = list(rows(guest, ARTICLES + "/page", q=char))
        assert 0 < len(results) < baseline
        assert item in {row["id"] for row in results}
        assert all("body" not in row for row in results)

    body_hit = query(guest, ARTICLES + "/page", q=term)["records"]
    assert len(body_hit) == 1 and body_hit[0]["id"] == target and body_hit[0]["matchField"] == "BODY"
    assert term in body_hit[0]["matchSnippet"] and "body" not in body_hit[0]
    assert len(body_hit[0]["matchSnippet"]) <= 160

    hidden = marker + "隐藏正文"
    pending = submit(marker + "待审名称", hidden)
    rejected = submit(marker + "驳回名称", hidden)
    reviewer.call(f"{ARTICLES}/{rejected}/reject", {"reason": "请补充完整出处"})
    offline = submit(marker + "下架名称", hidden, True)
    post(reviewer, f"{ARTICLES}/{offline}/offline")
    draft_title = marker + "草稿名称"
    draft = editor.call(target_path + "/revisions", {
        "draft": True, "baseVersion": 1, "changeNote": "边界检查草稿",
        "content": fields(draft_title, hidden),
    })
    assert draft["status"] == "DRAFT"

    source_title = marker + "合并来源"
    source = submit(source_title, hidden, True)
    preview = query(admin, "/api/maintenance/merge/preview", sourceId=source, targetId=target)
    admin.call("/api/maintenance/merge", {
        "sourceId": source, "targetId": target, "sourceVersion": preview["source"]["version"],
        "targetVersion": preview["target"]["version"],
    })
    merged_hits = query(guest, ARTICLES + "/page", q=source_title)["records"]
    assert all(row["id"] != source and "body" not in row for row in merged_hits)
    assert any(row["id"] == target and row["matchField"] == "ALIASES" for row in merged_hits)
    assert guest.call(f"{ARTICLES}/{source}")["id"] == target
    assert not query(guest, ARTICLES + "/page", q=hidden)["records"]
    for suffix, article_id in (
        ("待审名称", pending), ("驳回名称", rejected), ("下架名称", offline), ("草稿名称", draft["id"]),
    ):
        assert not query(guest, ARTICLES + "/page", q=marker + suffix)["records"]
        guest.call(f"{ARTICLES}/{article_id}", status=404)
    for path, client in (
        (ARTICLES + "/page", guest), (ARTICLES + "/recent-changes", guest),
        (ARTICLES + "/mine", editor), (ARTICLES + "/review", reviewer),
        (APPLICATIONS, reviewer), (APPLICATIONS + "/editors", reviewer),
        (target_path + "/comments", guest), (GROUPS, reviewer), ("/api/me/notifications", editor),
    ):
        expect_page_error(client, path, size=1000)
        expect_page_error(client, path, current=0)
        expect_page_error(client, path, size=0)
        expect_page_error(client, path, current=9223372036854775807, size=100)
    expect_page_error(guest, ARTICLES + "/page", size=99999)
    assert query(guest, ARTICLES + "/page", size=100)["size"] == 100
    beyond = query(guest, ARTICLES + "/page", q=marker, current=500, size=5)
    assert beyond["current"] == 500 and beyond["total"] > 0 and beyond["records"] == []
    changes = list(rows(guest, ARTICLES + "/recent-changes", categoryId=category_id))
    assert not ({source, pending, rejected, draft["id"], offline} & {row["articleId"] for row in changes})
    return target, source


def concurrent_calls(calls):
    start = Barrier(len(calls))

    def run(client, path, payload):
        start.wait(timeout=10)
        try:
            return 200, client.call(path, payload)
        except AssertionError as error:
            detail = error.args[0]
            if isinstance(detail, tuple) and len(detail) == 3 and detail[1] == detail[2]["code"] == 409:
                return 409, None
            raise

    with ThreadPoolExecutor(max_workers=len(calls)) as pool:
        futures = [pool.submit(run, *args) for args in calls]
        return [future.result() for future in futures]


def quiz_checks(origin, first, second, reviewer, user):
    path = APPLICATIONS + "/quiz"
    another_session = Client(origin)
    another_session.login(user, PASSWORD)
    starts = concurrent_calls([(client, path + "/start", {}) for client in (first, another_session)])
    assert [status for status, _ in starts] == [200, 200]
    started = starts[0][1]
    assert started == starts[1][1] and started["totalQuestions"] == 10
    assert len({row["id"] for row in started["questions"]}) == 10
    for row in started["questions"]:
        assert {"correctOption", "explanation"}.isdisjoint(row)

    failed_id = started["attemptId"]
    submit = path + "/submit"
    payload = {"attemptId": failed_id, "answers": answer_sheet(started, 40)}
    first.call(submit, {"attemptId": failed_id, "answers": {}}, status=400)
    invalid = dict(payload["answers"])
    invalid.pop(next(iter(invalid)))
    invalid["9223372036854775807"] = "A"
    first.call(submit, {**payload, "answers": invalid}, status=400)
    first.call(submit, {**payload, "answers": {**payload["answers"], "0": "D"}}, status=400)
    invalid = dict(payload["answers"])
    invalid[next(iter(invalid))] = "Z"
    first.call(submit, {**payload, "answers": invalid}, status=400)
    second.call(submit, payload, status=404)
    graded = concurrent_calls([(client, submit, {**payload, "score": 100, "passed": True})
                               for client in (first, another_session)])
    assert sorted(status for status, _ in graded) == [200, 409]
    result = next(result for status, result in graded if status == 200)
    assert result["score"] == 40 and not result["passed"] and len(result["details"]) == 10
    first.call(submit, payload, status=409)
    first.call(APPLICATIONS, {"reason": "验证不及格成绩", "quizAttemptId": failed_id}, status=400)

    passed = grade(first, 90)
    second.call(APPLICATIONS, {"reason": "验证答卷所有权", "quizAttemptId": passed}, status=400)
    accepted = first.call(APPLICATIONS, {"reason": "边界验证通过", "quizAttemptId": passed,
                                        "score": 100, "passed": False}, status=201)
    assert accepted["quizScore"] == 90
    first.call(APPLICATIONS, {"reason": "验证重复待审", "quizAttemptId": passed}, status=409)
    open_before_approval = post(first, path + "/start")
    post(reviewer, f"{APPLICATIONS}/{accepted['id']}/approve")
    first.call(submit, {"attemptId": open_before_approval["attemptId"],
                        "answers": answer_sheet(open_before_approval, 100)}, status=403)
    reviewer.call(f"{APPLICATIONS}/editors/{user}/revoke", {"reason": "测试旧答卷的生命周期"})
    first.call(submit, {"attemptId": open_before_approval["attemptId"],
                        "answers": answer_sheet(open_before_approval, 100)}, status=409)
    first.call(APPLICATIONS, {"reason": "验证已使用凭证", "quizAttemptId": passed}, status=400)
    assert first.call(path + "/status")["hasPassed"] is False


def comment_checks(origin, guest, author, reporter, reviewer, target, source, reporter_name, marker):
    comments = f"{ARTICLES}/{target}/comments"
    text = "仅用于边界验证 <样例> %_! " + marker + "\n" + "长" * 410
    author.call(comments, {"content": "长" * 501}, status=400)
    author.call(f"{ARTICLES}/{source}/comments", {"content": text})
    row = next(row for row in rows(author, comments) if row["content"] == text)
    assert row["owned"]
    comment_id = row["id"]
    report = f"/api/comments/{comment_id}/reports"
    handle = f"{GROUPS}/comments/{comment_id}/handle"
    data = {"kind": "MISINFO", "description": "核对资料出处 " + marker}
    draft_verdict = {"status": "DISMISSED", "feedback": "核实后保留 " + marker}
    author.call(report, data, status=400)
    reporter.call(report, {**data, "description": "长" * 501}, status=400)
    guest.call(report, data, status=401)
    guest.call(GROUPS, status=401)
    reporter.call(GROUPS, status=403)
    reporter.call(handle, draft_verdict, status=403)
    same_reporter = Client(origin)
    same_reporter.login(reporter_name, PASSWORD)
    result = concurrent_calls([(client, report, data) for client in (reporter, same_reporter)])
    assert sorted(status for status, _ in result) == [200, 409]
    reporter.call(report, data, status=409)

    reporter.call(f"/api/comments/{comment_id}/like", {"liked": True}, method="PUT")
    reporter.call(f"/api/comments/{comment_id}/like", {"liked": True}, method="PUT")
    assert next(row for row in rows(reporter, comments) if row["id"] == comment_id)["likes"] == 1
    target_path = f"{ARTICLES}/{target}"
    post(reviewer, target_path + "/offline")
    guest.call(comments, status=404)
    reporter.call(report, data, status=404)
    reporter.call(f"/api/comments/{comment_id}/like", {"liked": True}, method="PUT", status=404)

    def batch(status):
        return next(row for row in rows(reviewer, GROUPS, status=status) if row["commentId"] == comment_id)

    pending = batch("PENDING")
    assert pending["reportCount"] == 1
    report_id = pending["lastReportId"]
    details_path = f"{GROUPS}/{report_id}/details"
    reporter.call(details_path + "?status=PENDING", status=403)
    assert query(reviewer, details_path, status="PENDING")["records"][0]["description"] == data["description"]
    reviewer.call(handle, {**draft_verdict, "lastReportId": report_id, "feedback": " "}, status=400)
    reviewer.call(handle, draft_verdict, status=400)
    reviewer.call(handle, {**draft_verdict, "lastReportId": report_id})
    assert batch("DISMISSED")["commentDeleted"] is False
    post(reviewer, target_path + "/restore")
    reporter.call(report, {**data, "kind": "OTHER"})
    reviewer.call(handle, {**draft_verdict, "lastReportId": report_id}, status=409)
    new_report_id = batch("PENDING")["lastReportId"]
    verdict = {"status": "RESOLVED", "feedback": "核对后删除 " + marker, "lastReportId": new_report_id}
    reviewer.call(handle, verdict)
    reviewer.call(handle, verdict, status=409)
    reporter.call(report, data, status=404)
    assert all(row["id"] != comment_id for row in rows(guest, comments))
    audit = batch("RESOLVED")
    assert audit["commentDeleted"] and audit["commentContent"] == text and audit["feedback"] == verdict["feedback"]
    assert audit["reviewer"] == "reviewer01" and audit["handledAt"] and len(audit["reports"]) == 1
    assert batch("DISMISSED")["feedback"] == draft_verdict["feedback"]
    for client, reason in ((author, "您的评论因违规已删除"), (reporter, "评论举报已处理")):
        assert any(reason in row["message"] and verdict["feedback"] in row["message"]
                   for row in rows(client, "/api/me/notifications"))


def account_checks(origin, guest, user, reporter, reviewer, admin, admin_password,
                   reviewer_password, name, target, marker, check_last_reviewer):
    profile = "/api/auth/profile"
    deactivate = "/api/auth/deactivate"
    email = credentials(name)["email"]
    altered = "unverified." + email
    updated = user.call(profile, {"displayName": "注销测试用户", "email": altered}, method="PUT")
    assert updated["displayName"] == "注销测试用户" and user.call(profile)["email"] == email
    assert guest.call("/api/auth/me")["demoEmailCodeEnabled"] is False, "请关闭 WIKI_DEMO_EMAIL_CODE 后运行"
    guest.call("/api/auth/email/login/code", {"email": email}, status=403)
    guest.call("/api/auth/email/login", {"email": email, "code": "000000"}, status=403)
    user.call("/api/auth/email/code", {"email": altered}, status=403)
    user.call("/api/auth/email", {"email": altered, "code": "000000"}, method="PUT", status=403)
    admin.call(deactivate, {"password": admin_password}, status=403)
    if check_last_reviewer:
        reviewer.call(deactivate, {"password": reviewer_password}, status=409)
        assert reviewer.call("/api/auth/me")["role"] == "REVIEWER"
    else:
        print("最后一位审核员注销检查已跳过。仅在确认隔离库只有 reviewer01 时加 --check-last-reviewer。")
    second_session = Client(origin)
    second_session.login(name, PASSWORD)
    discussion = f"{ARTICLES}/{target}/comments"
    user.call(discussion, {"content": marker + "注销后匿名保留"})
    stored = next(row for row in rows(user, discussion) if marker + "注销后匿名保留" == row["content"])
    user.call(deactivate, {"password": "incorrect"}, status=400)
    assert user.call("/api/auth/me")["authenticated"]
    user.call(deactivate, {"password": PASSWORD})
    user.call(profile, status=401)
    second_session.call(profile, status=401)
    second_session.call(discussion, {"content": "此评论不可提交"}, status=401)
    assert not second_session.call("/api/auth/me")["authenticated"]
    for username in (name, email):
        guest.call("/api/auth/login", {"username": username, "password": PASSWORD}, status=401)
    anonymous = next(row for row in rows(guest, discussion) if row["id"] == stored["id"])
    assert anonymous["displayName"] == "已注销用户" and not anonymous["owned"]
    reporter.call(f"/api/comments/{anonymous['id']}/reports", {"kind": "OTHER", "description": marker})
    batch = next(row for row in rows(reviewer, GROUPS, status="PENDING") if row["commentId"] == anonymous["id"])
    reviewer.call(f"{GROUPS}/comments/{anonymous['id']}/handle", {
        "status": "DISMISSED", "feedback": "匿名化后仍可复核评论", "lastReportId": batch["lastReportId"],
    })


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--origin", default="http://127.0.0.1:8080")
    parser.add_argument("--check-last-reviewer", action="store_true",
                        help="仅在隔离库确实只有 reviewer01 一个审核员时启用永久注销边界检查")
    args = parser.parse_args()
    admin_password = os.environ.get("WIKI_ADMIN_PASSWORD")
    if not admin_password:
        parser.error("请设置隔离库 admin01 的 WIKI_ADMIN_PASSWORD")
    reviewer_password = os.environ.get("WIKI_REVIEWER_PASSWORD", "123456")
    guest, editor, reviewer, admin = (Client(args.origin) for _ in range(4))
    if guest.call("/api/auth/me")["demoEmailCodeEnabled"]:
        parser.error("请关闭 WIKI_DEMO_EMAIL_CODE 后运行专项测试")
    assert editor.login("editor01")["role"] == "EDITOR"
    assert reviewer.login("reviewer01", reviewer_password)["role"] == "REVIEWER"
    assert admin.login("admin01", admin_password)["role"] == "ADMIN"
    stamp = uuid.uuid4().hex[:14]
    name, reporter_name = "edge_" + stamp, "peer_" + stamp
    user, other = register(args.origin, name), register(args.origin, reporter_name)
    marker = "边界" + stamp
    target, source = search_checks(guest, editor, reviewer, admin, marker)
    print("通过 搜索字面量、分页边界、摘要和公开状态隔离", flush=True)
    quiz_checks(args.origin, user, other, reviewer, name)
    print("通过 答卷所有权、评分、并发交卷与资格撤销边界", flush=True)
    comment_checks(args.origin, guest, user, other, reviewer, target, source, reporter_name, marker)
    print("通过 评论长度、合并与下架、并发举报、批次审计和双方通知", flush=True)
    account_checks(args.origin, guest, user, other, reviewer, admin, admin_password, reviewer_password,
                   name, target, marker, args.check_last_reviewer)
    print("通过 账号角色保护、邮箱变更边界和跨会话注销")


if __name__ == "__main__":
    main()
