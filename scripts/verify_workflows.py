"""Exercise the deployed wiki with independent cookie sessions on a demo database."""
import argparse
import json
import os
import time
import urllib.error
import urllib.request
from urllib.parse import quote
from http.cookiejar import CookieJar


class Client:
    def __init__(self, origin):
        self.origin = origin.rstrip("/")
        self.opener = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(CookieJar()))

    def call(self, path, payload=None, *, method=None, status=200):
        body = None if payload is None else json.dumps(payload, ensure_ascii=False).encode()
        request = urllib.request.Request(self.origin + path, body, {"Content-Type": "application/json"}, method=method)
        try:
            response = self.opener.open(request, timeout=10)
        except urllib.error.HTTPError as error:
            response = error
        with response:
            result = json.load(response)
            assert response.status == status and result["code"] == status, (path, response.status, result)
            return result["data"]

    def login(self, username, password="123456"):
        return self.call("/api/auth/login", {"username": username, "password": password})


def phase_one(origin):
    guest, author, other, reviewer = (Client(origin) for _ in range(4))
    author.login("editor01")
    other.login("editor02")
    reviewer.login("reviewer01")
    stamp = str(time.time_ns())
    initial = {"title": "版本验收 " + stamp, "categoryId": 1,
               "summary": "标题和摘要搜索关键词 " + stamp, "body": "## 概述\n版本一正文",
               "aliases": "验收别称", "basicInfo": {"学科": "验证"}}
    new = author.call("/api/articles", initial, status=201)
    article = f"/api/articles/{new['id']}"
    guest.call(article, status=404)
    other.call(article + "/withdraw", method="POST", status=403)
    reviewer.call(article + "/reject", {"reason": ""}, status=400)
    reviewer.call(article + "/reject", {"reason": "完善内容后重提"})
    rejected = author.call("/api/articles/mine?status=REJECTED")
    assert any(row["id"] == new["id"] and row["rejectReason"] for row in rejected["records"])
    published = author.call("/api/articles", initial, status=201)
    article = f"/api/articles/{published['id']}"
    reviewer.call(article + "/approve", method="POST")
    public = guest.call(article)
    assert public["version"] == 1 and public["basicInfo"]["学科"] == "验证"
    assert guest.call(f"/api/articles/page?q={stamp}&categoryId=1&current=1&size=1")["total"] == 1
    assert not guest.call(f"/api/articles/page?q={stamp}&categoryId=2")["records"]
    assert not guest.call("/api/articles/page?q=%E7%89%88%E6%9C%AC%E4%B8%80%E6%AD%A3%E6%96%87")["records"]
    revised = {**initial, "body": "## 概述\n版本二正文", "aliases": "修订别称", "basicInfo": {}}
    submission = {"baseVersion": 1, "content": revised, "changeNote": "补充正文", "draft": True}
    draft = author.call(article + "/revisions", submission)
    assert draft["status"] == "DRAFT"
    assert author.call(f"/api/articles/drafts/{draft['id']}")["body"] == revised["body"]
    other.call(f"/api/articles/drafts/{draft['id']}", status=404)
    assert any(row["id"] == draft["id"] for row in author.call("/api/articles/mine?status=DRAFT")["records"])
    submission.update(draftId=draft["id"], draft=False)
    pending = author.call(article + "/revisions", submission)
    assert pending["status"] == "PENDING" and guest.call(article)["body"] == initial["body"]
    assert reviewer.call(f"/api/articles/review/{pending['id']}/base")["body"] == initial["body"]
    reviewer.call(f"/api/articles/{pending['id']}/reject", {"reason": "请核对摘要"})
    assert guest.call(article)["version"] == 1
    submission.pop("draftId")
    withdrawn = author.call(article + "/revisions", submission)
    author.call(f"/api/articles/{withdrawn['id']}/withdraw", method="POST")
    submitted = author.call(article + "/revisions", submission)
    stale = other.call(article + "/revisions", submission)
    reviewer.call(f"/api/articles/{submitted['id']}/approve", method="POST")
    reviewer.call(f"/api/articles/{stale['id']}/approve", method="POST", status=409)
    after = guest.call(article)
    assert after["id"] == public["id"] and after["version"] == 2 and after["body"] == revised["body"]
    assert after["basicInfo"] == {} and after["aliases"] == "修订别称"
    assert [v["version"] for v in guest.call(article + "/versions")] == [2, 1]
    assert guest.call(article + "/versions/1")["body"] == initial["body"]
    assert guest.call(article + "/versions/2")["body"] == revised["body"]
    guest.call(f"/api/articles/{submitted['id']}", status=404)
    reviewer.call(article + "/offline", method="POST")
    guest.call(article, status=404)
    reviewer.call(article + "/restore", method="POST")
    print("通过 阶段一，搜索、新投稿驳回重提、修订草稿权限、撤回、发布、冲突、历史、下架与恢复")
    return published["id"]


def phase_two(origin, article_id):
    reader, second, reviewer, guest = (Client(origin) for _ in range(4))
    stamp = str(time.time_ns())
    name = "flow_" + stamp
    password = "Demo-verify-2026"
    email = name + "@example.test"
    fields = {"username": name, "email": email, "password": password}
    assert reader.call("/api/auth/register", fields, status=201)["role"] == "USER"
    guest.call("/api/auth/register", fields, status=409)
    second.call("/api/auth/register", {**fields, "username": "other_" + stamp,
                "email": "other_" + email}, status=201)
    profile = reader.call("/api/auth/profile", {"displayName": "流程演示读者", "email": email}, method="PUT")
    assert profile["displayName"] == "流程演示读者"
    reader.call("/api/auth/password", {"currentPassword": "wrong", "newPassword": password + "!"}, method="PUT", status=400)
    reader.call("/api/auth/password", {"currentPassword": password, "newPassword": password + "!"}, method="PUT")
    reader.call("/api/auth/logout", method="POST")
    assert reader.login(email, password + "!")["username"] == name
    reviewer.login("reviewer01")
    portal = "/api/editor-applications"
    first = reader.call(portal, {"reason": "先验证撤回申请"}, status=201)
    second.call(f"{portal}/{first['id']}/withdraw", method="POST", status=404)
    reader.call(f"{portal}/{first['id']}/withdraw", method="POST")
    assert reader.call(portal + "/mine")[0]["status"] == "WITHDRAWN"
    rejected = reader.call(portal, {"reason": "先验证审批驳回"}, status=201)
    reviewer.call(f"{portal}/{rejected['id']}/reject", {"reason": "请补充资料"})
    assert reader.call(portal + "/mine")[0]["status"] == "REJECTED"
    application = reader.call(portal, {"reason": "申请整理百科词条"}, status=201)
    reader.call(portal, {"reason": "重复申请"}, status=409)
    reader.call(f"{portal}/{application['id']}/approve", method="POST", status=403)
    snapshot = guest.call(f"/api/articles/{article_id}")
    endpoint = f"/api/articles/{article_id}/revisions"
    revision = {"baseVersion": snapshot["version"], "changeNote": "获批后修订", "draft": False,
                "content": {**snapshot, "body": snapshot["body"] + "\n\n通过编辑资格后的修订"}}
    reader.call(endpoint, revision, status=403)
    assert any(row["id"] == application["id"] for row in reviewer.call(portal + "?status=PENDING")["records"])
    reviewer.call(f"{portal}/{application['id']}/approve", method="POST")
    change = reader.call(endpoint, revision)
    assert reader.call("/api/auth/me")["role"] == "EDITOR"
    reviewer.call(f"/api/articles/{change['id']}/approve", method="POST")
    assert "通过编辑资格后的修订" in guest.call(f"/api/articles/{article_id}")["body"]
    reviewer.call(f"{portal}/editors/{name}/revoke", {"reason": "演示撤销权限"})
    reader.call(endpoint, revision, status=403)
    assert reader.call(portal + "/mine")[0]["status"] == "REVOKED"
    assert reader.call("/api/auth/me")["role"] == "USER"

    favorites = "/api/me/favorites"
    reader.call(f"{favorites}/{article_id}", method="POST")
    reader.call("/api/me/favorite-groups", {"name": "课程复习"})
    group = reader.call("/api/me/favorite-groups")[0]["id"]
    second.call(f"/api/me/favorite-groups/{group}", {"name": "他人"}, method="PUT", status=404)
    reader.call(f"/api/me/favorite-groups/{group}", {"name": "百科复习"}, method="PUT")
    reader.call(f"{favorites}/{article_id}", {"groupId": group, "note": "复习备注"}, method="PUT")
    assert reader.call(f"{favorites}?groupId={group}")["records"][0]["note"] == "复习备注"
    assert second.call(favorites)["total"] == 0
    reader.call(f"/api/me/favorite-groups/{group}", method="DELETE")
    assert reader.call(f"{favorites}?groupId=0")["total"] == 1
    reader.call(f"/api/me/history/{article_id}", method="POST")
    assert reader.call("/api/me/history")["records"][0]["articleId"] == article_id
    reader.call("/api/me/history", method="DELETE")
    assert reader.call("/api/me/history")["total"] == 0

    comments = f"/api/articles/{article_id}/comments"
    guest.call(comments, {"content": "游客评论"}, status=401)
    reader.call(comments, {"content": "讨论区联调意见"})
    comment = guest.call(comments)["records"][0]
    assert not comment["owned"] and comment["content"] == "讨论区联调意见"
    second.call(f"/api/comments/{comment['id']}/like", {"liked": True}, method="PUT")
    second.call(f"/api/comments/{comment['id']}/like", {"liked": True}, method="PUT")
    assert second.call(comments)["records"][0]["likes"] == 1
    second.call(f"/api/comments/{comment['id']}", method="DELETE", status=403)
    reader.call(f"/api/comments/{comment['id']}", method="DELETE")
    assert guest.call(comments)["total"] == 0

    feedback = f"/api/articles/{article_id}/reports"
    for kind, status in (("CORRECTION", "RESOLVED"), ("REPORT", "DISMISSED")):
        reader.call(feedback, {"kind": kind, "description": f"验证 {kind} 的反馈流程"})
        report = reader.call("/api/me/reports")["records"][0]
        assert report["status"] == "PENDING"
        second.call("/api/reports?status=PENDING", status=403)
        handler = f"/api/reports/{report['id']}/handle"
        reader.call(handler, {"status": status, "feedback": "越权操作"}, status=403)
        reviewer.call(handler, {"status": status, "feedback": "已核对并记录结果"})
        reviewer.call(handler, {"status": status, "feedback": "重复处理"}, status=409)
        assert reader.call("/api/me/reports")["records"][0]["status"] == status
    assert any(row["destination"] == "REPORTS" and "已核对" in row["message"]
               for row in reader.call("/api/me/notifications")["records"])
    assert reader.call("/api/me/notifications/unread") >= 6
    assert second.call("/api/me/notifications/unread") == 0
    reader.call("/api/me/notifications/read", method="POST")
    assert reader.call("/api/me/notifications/unread") == 0
    print("通过 阶段二，注册、改资料密码、申请撤回与审批撤销、修订发布、收藏历史、评论点赞、纠错举报反馈与通知")
    return article_id


def phase_three(origin, article_id, admin_password):
    admin, guest, editor, reviewer = (Client(origin) for _ in range(4))
    assert admin.login("admin01", admin_password)["role"] == "ADMIN"
    editor.login("editor01")
    reviewer.login("reviewer01")
    reviewer.call("/api/categories", {"name": "越权分类"}, status=403)
    editor.call("/api/maintenance/operations", status=403)
    guest.call("/api/maintenance/operations", status=401)
    stamp = str(time.time_ns())

    root = admin.call("/api/categories", {"name": "验收父分类 " + stamp})
    leaf = admin.call("/api/categories", {"name": "验收子分类 " + stamp, "parentId": root["id"]})
    leaf = admin.call(f"/api/categories/{leaf['id']}", {"name": "已修改子类 " + stamp}, method="PUT")
    assert leaf["parentId"] == root["id"]
    admin.call(f"/api/categories/{root['id']}/delete", method="POST", status=409)
    unused = admin.call("/api/categories", {"name": "空白分类 " + stamp, "parentId": root["id"]})
    admin.call(f"/api/categories/{unused['id']}/delete", method="POST")
    assert unused["id"] not in [row["id"] for row in guest.call("/api/categories")]
    endpoint = f"/api/articles/{article_id}"

    def publish(title, body, aliases=""):
        row = editor.call("/api/articles", {"title": title, "categoryId": 1, "summary": "阶段三验收摘要",
                          "body": body, "aliases": aliases}, status=201)
        reviewer.call(f"/api/articles/{row['id']}/approve", method="POST")
        return row

    duplicate = publish("待合并词条 " + stamp, "保留此归档词条的正文", "来源旧别名")
    old_id = duplicate["id"]
    ref = publish("引用词条 " + stamp, f"站内引用 [{duplicate['title']}](#/article/{old_id})")
    ref_endpoint = f"/api/articles/{ref['id']}"
    editor.call(f"/api/me/favorites/{old_id}", method="POST")
    editor.call(f"/api/me/favorites/{old_id}", {"note": "合并前的收藏备注"}, method="PUT")
    editor.call(f"/api/articles/{old_id}/comments", {"content": "合并前的讨论"})
    reclass = "/api/maintenance/categorize"
    admin.call(reclass, {"articleIds": [article_id, old_id], "categoryId": leaf["id"]})
    assert guest.call(endpoint)["categoryId"] == leaf["id"]
    assert guest.call(f"/api/articles/page?categoryId={root['id']}&size=10")["total"] == 2
    admin.call(f"/api/categories/{leaf['id']}/delete", method="POST", status=409)
    before_merge = guest.call(endpoint)
    link = f"/api/maintenance/merge/preview?sourceId={old_id}&targetId={article_id}"
    preview = admin.call(link)
    assert preview["source"]["id"] == old_id and preview["target"]["id"] == article_id
    assert preview["references"] == preview["favoriteUsers"] == preview["discussionComments"] == 1
    merge = "/api/maintenance/merge"
    payload = {"sourceId": old_id, "targetId": article_id,
               "sourceVersion": preview["source"]["version"], "targetVersion": preview["target"]["version"]}
    admin.call(merge, {**payload, "targetVersion": 1}, status=409)
    admin.call(merge, payload)
    assert guest.call(f"/api/articles/{old_id}")["id"] == article_id
    assert guest.call(f"/api/articles/page?q={quote(duplicate['title'])}")["total"] == 0
    assert str(old_id) in guest.call(ref_endpoint)["body"]
    assert any(row["id"] == old_id for row in guest.call(endpoint + "/archives"))
    assert guest.call(f"/api/articles/{old_id}/versions/1")["body"] == "保留此归档词条的正文"
    assert guest.call(endpoint + "/comments")["records"][0]["content"] == "合并前的讨论"
    assert editor.call("/api/me/favorites")["records"][0]["note"] == "合并前的收藏备注"
    merged = guest.call(endpoint)
    assert duplicate["title"] in merged["aliases"] and "来源旧别名" in merged["aliases"]

    rollback = f"/api/maintenance/articles/{article_id}/rollback"
    ready = admin.call(rollback + "/preview?version=1")
    assert ready["article"]["version"] == merged["version"] and ready["newVersion"] == merged["version"] + 1
    admin.call(rollback, {"version": 1, "currentVersion": before_merge["version"]}, status=409)
    admin.call(rollback, {"version": 1, "currentVersion": merged["version"]})
    recovered = guest.call(endpoint)
    assert recovered["version"] == ready["newVersion"] and recovered["categoryId"] == leaf["id"]
    assert recovered["body"] == guest.call(endpoint + "/versions/1")["body"]
    assert guest.call(endpoint + f"/versions/{merged['version']}")["body"] == merged["body"]
    assert "来源旧别名" in recovered["aliases"] and guest.call(f"/api/articles/{old_id}")["id"] == article_id
    history = admin.call("/api/maintenance/operations?size=50")
    operations = {row["operation"] for row in history["records"] if row["actor"] == "admin01"}
    assert {"CATEGORY_CREATE", "CATEGORY_UPDATE", "CATEGORY_DELETE", "ARTICLE_CATEGORIZE",
            "ARTICLE_MERGE", "ARTICLE_ROLLBACK"} <= operations
    print("通过 阶段三，管理员权限、分类树与批量归类、合并预览、旧链与归档保留、回退和审计记录")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--origin", default="http://127.0.0.1:8080")
    parser.add_argument("--through", type=int, choices=(1, 2, 3), default=3)
    args = parser.parse_args()
    admin_password = os.environ.get("WIKI_ADMIN_PASSWORD")
    if args.through == 3 and not admin_password:
        parser.error("运行阶段三前需设置 WIKI_ADMIN_PASSWORD")
    article_id = phase_one(args.origin)
    if args.through >= 2:
        phase_two(args.origin, article_id)
    if args.through == 3:
        phase_three(args.origin, article_id, admin_password)


if __name__ == "__main__":
    main()
