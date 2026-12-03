"""Exercise the deployed wiki with independent cookie sessions on a demo database."""
import argparse
import json
import os
import time
import urllib.error
import urllib.request
from urllib.parse import urlencode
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


def query(client, path, **params):
    return client.call(f"{path}?{urlencode(params)}")


def verify_search_order(guest, editor, reviewer, stamp):
    term = "检索验收" + stamp
    base = {"categoryId": 1, "summary": "排序用摘要", "body": "排序用正文"}
    matches = (
        ("TITLE_EXACT", {"title": term}),
        ("TITLE", {"title": "标题包含 " + term}),
        ("ALIASES", {"title": "别名专用 " + stamp, "aliases": term}),
        ("SUMMARY", {"title": "摘要专用 " + stamp, "summary": "前缀 " + term}),
        ("BODY", {"title": "正文专用 " + stamp, "body": "## 上文\n\n**" + term + "** 后续正文"}),
    )
    expected = []
    for field, fields in matches:
        row = editor.call("/api/articles", {**base, **fields}, status=201)
        reviewer.call(f"/api/articles/{row['id']}/approve", method="POST")
        expected.append((row["id"], field))
    search = "/api/articles/page"
    results = query(guest, search, q=term, categoryId=1, size=3)
    assert results["total"] == 5 and results["pages"] == 2
    second = query(guest, search, q=term, categoryId=1, size=3, current=2)
    records = results["records"] + second["records"]
    assert [(row["id"], row["matchField"]) for row in records] == expected
    snippet = records[-1]["matchSnippet"]
    assert term in snippet and "后续正文" in snippet and "**" not in snippet and "##" not in snippet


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
    body_matches = query(guest, "/api/articles/page", q="版本一正文", size=50)["records"]
    body_match = next(row for row in body_matches if row["id"] == public["id"])
    assert body_match["matchField"] == "BODY" and "版本一正文" in body_match["matchSnippet"]
    verify_search_order(guest, author, reviewer, stamp)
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
    print("通过 阶段一，搜索排序和正文片段、新投稿驳回重提、修订草稿权限、撤回、发布、冲突、历史、下架与恢复")
    return published["id"]


# 014 中的演示题按题干匹配，抽题顺序和自增 ID 都可以变化。
DEMO_QUIZ_ANSWERS = {
    "一项政策的效果存在争议，多份可靠来源给出了不同结论。怎样写最合适？": "B",
    "词条草稿称某产品是「业界最出色的选择」。怎样修改？": "D",
    "大量专业资料支持某项共识，少量来源介绍一个边缘观点。应如何呈现？": "A",
    "为一项有争议的医疗统计寻找出处，以下哪个最适合优先核实？": "C",
    "某公司官网声称其市场份额全国第一。如何确认这一市场排名？": "B",
    "一条引文的标题非常相关，但原文没有支持词条中的具体数字。应怎样处理？": "D",
    "发现一篇版权保留的文章完整介绍了词条主题。哪种使用方式合适？": "C",
    "需要保留历史文件中的一句原话以便读者理解。应怎样做？": "A",
    "一张拟配图在网络上可免费下载，但页面未说明许可。应如何处理？": "D",
    "为较长的科普词条写导语，最合适的内容是什么？": "B",
    "词条已按主题分节，需要加入同一主题的一项例外。宜怎样编辑？": "A",
    "给概念首次出现处添加站内链接时，最清楚的链接文字是什么？": "C",
    "拟建词条的主题已经有成熟词条，仅名称不同。应怎样做？": "B",
    "可靠来源证实词条中的一个年份写错，其他内容没有问题。应怎样处理？": "D",
    "两个名称非常相似的词条分别描述不同的概念。应怎样处理？": "A",
    "另一位编辑撤回了你的更改，你认为原来的证据仍然有效。下一步最合适的是？": "C",
    "讨论中有人对贡献者作人身攻击。你的回应应当是？": "A",
    "你与词条描述的组织存在雇佣关系，希望新增一条有争议的评价。应怎样做？": "D",
}


def verify_editor_quiz(reader, second, guest, reviewer):
    portal = "/api/editor-applications"
    quiz = portal + "/quiz"
    guest.call(quiz + "/status", status=401)
    reviewer.call(quiz + "/start", method="POST", status=403)
    assert reader.call(quiz + "/status")["hasPassed"] is False
    reader.call(portal, {"reason": "跳过答题"}, status=400)
    started = reader.call(quiz + "/start", method="POST")
    attempt = started["attemptId"]
    questions = started["questions"]
    assert len({row["id"] for row in questions}) == started["totalQuestions"] == 10
    assert started["passScore"] == 80
    assert all(set(row) == {"id", "topic", "question", "optionA", "optionB", "optionC", "optionD"} for row in questions)
    correct = {str(row["id"]): DEMO_QUIZ_ANSWERS[row["question"]] for row in questions}
    reader.call(portal, {"reason": "未交卷", "quizAttemptId": attempt}, status=400)
    second.call(quiz + "/submit", {"attemptId": attempt, "answers": correct}, status=404)
    answers = correct.copy()
    first_id = str(questions[0]["id"])
    answers[first_id] = "B" if answers[first_id] == "A" else "A"
    passed = reader.call(quiz + "/submit", {"attemptId": attempt, "answers": answers})
    assert passed["attemptId"] == attempt and passed["passed"] and passed["score"] == 90
    assert passed["correctCount"] == 9 and len(passed["details"]) == 10
    for detail in passed["details"]:
        key = str(detail["questionId"])
        assert detail["correctOption"] == correct[key] and detail["selectedOption"] == answers[key]
        assert detail["correct"] == (answers[key] == correct[key]) and detail["explanation"]
    reader.call(quiz + "/submit", {"attemptId": attempt, "answers": correct}, status=409)
    second.call(portal, {"reason": "套用他人测试", "quizAttemptId": attempt}, status=400)

    retry = reader.call(quiz + "/start", method="POST")
    retake = retry["attemptId"]
    reader.call(quiz + "/submit", {"attemptId": retake, "answers": {}}, status=400)
    wrong = {str(row["id"]): "B" if DEMO_QUIZ_ANSWERS[row["question"]] == "A" else "A"
             for row in retry["questions"]}
    failed = reader.call(quiz + "/submit", {"attemptId": retake, "answers": wrong, "score": 100, "passed": True})
    assert failed["score"] == 0 and failed["passed"] is False
    status = reader.call(quiz + "/status")
    assert status["hasPassed"] and status["latestScore"] == 0 and status["latestAttemptId"] == retake
    assert status["latestPassedAt"] == passed["submittedAt"]
    reader.call(portal, {"reason": "引用未通过答卷", "quizAttemptId": retake}, status=400)
    return passed


def verify_email_code(reader, guest, origin, name, current_email):
    change_path = "/api/auth/email"
    login_path = change_path + "/login"
    new_email = "changed_" + current_email
    target = {"email": new_email}
    demo_enabled = guest.call("/api/auth/me")["demoEmailCodeEnabled"]
    assert isinstance(demo_enabled, bool)
    assert reader.call("/api/auth/me")["demoEmailCodeEnabled"] is demo_enabled
    if not demo_enabled:
        guest.call(login_path + "/code", {"email": current_email}, status=403)
        guest.call(login_path, {"email": current_email, "code": "000000"}, status=403)
        reader.call(change_path + "/code", target, status=403)
        reader.call(change_path, {**target, "code": "000000"}, method="PUT", status=403)
        assert reader.call("/api/auth/profile")["email"] == current_email
        return current_email, demo_enabled

    def issue(client, path):
        data = client.call(path + "/code", target)
        assert data["email"] == new_email and data["expiresIn"] == 300 and data["resendCooldown"] == 60
        code = data["code"]
        assert len(code) == 6 and code.isascii() and code.isdigit()
        return {**target, "code": code}, {**target, "code": "000001" if code == "000000" else "000000"}

    guest.call(change_path + "/code", target, status=401)
    verification, wrong = issue(reader, change_path)
    reader.call(change_path + "/code", target, status=429)
    reader.call(change_path, wrong, method="PUT", status=400)
    assert reader.call("/api/auth/profile")["email"] == current_email
    assert reader.call(change_path, verification, method="PUT")["email"] == new_email
    assert reader.call("/api/auth/profile")["email"] == new_email
    reader.call(change_path, verification, method="PUT", status=400)

    rejected = Client(origin)
    verification, wrong = issue(rejected, login_path)
    for _ in range(5):
        rejected.call(login_path, wrong, status=400)
    rejected.call(login_path, verification, status=400)
    rejected.call(login_path + "/code", target, status=429)
    assert not rejected.call("/api/auth/me")["authenticated"]

    verification, wrong = issue(guest, login_path)
    guest.call(login_path, wrong, status=400)
    assert not guest.call("/api/auth/me")["authenticated"]
    identity = guest.call(login_path, verification)
    assert identity["username"] == name and identity["authenticated"] and identity["demoEmailCodeEnabled"] is True
    assert guest.call("/api/auth/profile")["email"] == new_email
    guest.call(login_path, verification, status=400)
    guest.call("/api/auth/logout", method="POST")
    return new_email, demo_enabled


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
    display_name = "流程演示读者 " + stamp
    profile = reader.call("/api/auth/profile", {"displayName": display_name, "email": "unverified_" + email}, method="PUT")
    assert profile["displayName"] == display_name and profile["email"] == email
    saved_profile = reader.call("/api/auth/profile")
    assert saved_profile["displayName"] == display_name and saved_profile["email"] == email
    reader.call("/api/auth/password", {"currentPassword": "wrong", "newPassword": password + "!"}, method="PUT", status=400)
    reader.call("/api/auth/password", {"currentPassword": password, "newPassword": password + "!"}, method="PUT")
    reader.call("/api/auth/logout", method="POST")
    assert reader.login(email, password + "!")["username"] == name
    email, demo_enabled = verify_email_code(reader, guest, origin, name, email)
    reviewer.login("reviewer01")
    portal = "/api/editor-applications"
    passed = verify_editor_quiz(reader, second, guest, reviewer)
    first = reader.call(portal, {"reason": "先验证撤回申请", "quizAttemptId": passed["attemptId"]}, status=201)
    assert first["quizScore"] == 90 and first["quizPassedAt"] == passed["submittedAt"]
    second.call(f"{portal}/{first['id']}/withdraw", method="POST", status=404)
    reader.call(f"{portal}/{first['id']}/withdraw", method="POST")
    assert reader.call(portal + "/mine")[0]["status"] == "WITHDRAWN"
    def retake_pass():
        test = reader.call(portal + "/quiz/start", method="POST")
        answers = {str(item["id"]): DEMO_QUIZ_ANSWERS[item["question"]] for item in test["questions"]}
        return reader.call(portal + "/quiz/submit", {"attemptId": test["attemptId"], "answers": answers})

    retake_pass()
    rejected = reader.call(portal, {"reason": "先验证审批驳回"}, status=201)
    reviewer.call(f"{portal}/{rejected['id']}/reject", {"reason": "请补充资料"})
    assert reader.call(portal + "/mine")[0]["status"] == "REJECTED"
    passed_again = retake_pass()
    application = reader.call(portal, {"reason": "申请整理百科词条"}, status=201)
    reader.call(portal, {"reason": "重复申请"}, status=409)
    reader.call(f"{portal}/{application['id']}/approve", method="POST", status=403)
    snapshot = guest.call(f"/api/articles/{article_id}")
    endpoint = f"/api/articles/{article_id}/revisions"
    revision = {"baseVersion": snapshot["version"], "changeNote": "获批后修订", "draft": False,
                "content": {**snapshot, "body": snapshot["body"] + "\n\n通过编辑资格后的修订"}}
    reader.call(endpoint, revision, status=403)
    review_rows = query(reviewer, portal, status="PENDING", q=name)["records"]
    review_application = next(row for row in review_rows if row["id"] == application["id"])
    assert review_application["quizScore"] == 100 and review_application["quizPassedAt"] == passed_again["submittedAt"]
    reviewer.call(f"{portal}/{application['id']}/approve", method="POST")
    change = reader.call(endpoint, revision)
    assert reader.call("/api/auth/me")["role"] == "EDITOR"
    reviewer.call(f"/api/articles/{change['id']}/approve", method="POST")
    assert "通过编辑资格后的修订" in guest.call(f"/api/articles/{article_id}")["body"]
    authored = prepare_deactivation_article(reader, guest, reviewer, display_name, stamp)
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
    verify_comment_reports(reader, second, reviewer, guest, article_id, origin)
    verify_deactivation(reader, reviewer, guest, origin, name, email, password + "!", display_name, authored, demo_enabled)
    email_result = "模拟验证码换绑与登录" if demo_enabled else "模拟验证码接口默认禁用"
    print(f"通过 阶段二，账号资料与密码、{email_result}、知识测试与资格审批、收藏历史、讨论与举报、最近更改、账号注销")
    return article_id


def prepare_deactivation_article(reader, guest, reviewer, display_name, stamp):
    changes = "/api/articles/recent-changes"
    fields = {"title": "注销验收词条 " + stamp, "categoryId": 1, "summary": "注销前发布的摘要", "body": "保留正文"}
    submitted = reader.call("/api/articles", fields, status=201)
    article_id = submitted["id"]
    article = f"/api/articles/{article_id}"
    before = query(guest, changes, author=display_name, categoryId=1)["records"]
    assert len(before) == 1 and before[0]["articleId"] != article_id
    reviewer.call(article + "/approve", method="POST")
    revision = {"baseVersion": 1, "draft": False, "changeNote": "为最近更改验证发布修订",
                "content": {**fields, "body": "保留修订后的正文"}}
    pending = reader.call(article + "/revisions", revision)
    before = query(guest, changes, author=display_name, categoryId=1)["records"]
    assert [row["version"] for row in before if row["articleId"] == article_id] == [1]
    reviewer.call(f"/api/articles/{pending['id']}/approve", method="POST")

    filters = {"author": display_name, "categoryId": 1}
    for window in ("", "24h", "7d"):
        page = query(guest, changes, **filters, range=window, size=1)
        assert page["total"] == page["pages"] == 3 and page["size"] == 1
        rows = [page["records"][0]]
        for current in (2, 3):
            rows.extend(query(guest, changes, **filters, range=window, current=current, size=1)["records"])
        own = [row for row in rows if row["articleId"] == article_id]
        assert [row["version"] for row in own] == [2, 1]
        assert [row["reviewedAt"] for row in rows] == sorted((row["reviewedAt"] for row in rows), reverse=True)
        assert own[0]["changeNote"] == revision["changeNote"] and own[0]["title"] == fields["title"]
        assert all(row["categoryId"] == 1 and row["categoryName"] and row["authorName"] == display_name for row in rows)
    assert not query(guest, changes, **{**filters, "categoryId": 2})["records"]
    assert not query(guest, changes, **{**filters, "author": "无此编辑者 " + stamp})["records"]
    guest.call(changes + "?range=30d", status=400)
    reviewer.call(article + "/offline", method="POST")
    assert not any(row["articleId"] == article_id for row in query(guest, changes, **filters)["records"])
    reviewer.call(article + "/restore", method="POST")
    assert any(row["articleId"] == article_id for row in query(guest, changes, **filters)["records"])

    draft = reader.call(article + "/revisions", {**revision, "baseVersion": 2, "draft": True})
    queued = reader.call(article + "/revisions", {**revision, "baseVersion": 2})
    assert draft["status"] == "DRAFT" and queued["status"] == "PENDING"
    assert not any(row["articleId"] == article_id and row["version"] > 2
                   for row in query(guest, changes, **filters)["records"])
    reader.call(article + "/comments", {"content": "注销后保留此评论"})
    return article_id, draft["id"], queued["id"]


def verify_comment_reports(reader, second, reviewer, guest, article_id, origin):
    other = Client(origin)
    other.login("editor02")
    discussion = f"/api/articles/{article_id}/comments"
    groups = "/api/comment-reports"
    count = groups + "/pending-count"
    for path in (groups, count):
        guest.call(path, status=401)
        second.call(path, status=403)
    baseline = reviewer.call(count)

    reader.call(discussion, {"content": "待集中处理的验收评论"})
    comment = guest.call(discussion)["records"][0]
    comment_id = comment["id"]
    report = f"/api/comments/{comment_id}/reports"
    handle = f"{groups}/comments/{comment_id}/handle"
    spam = {"kind": "SPAM", "description": "第一条举报说明"}
    abuse = {"kind": "ABUSE", "description": "另一位用户的说明"}
    guest.call(report, spam, status=401)
    reader.call(report, spam, status=400)
    second.call(report, {**spam, "description": " "}, status=400)
    second.call(report, {**spam, "description": "长" * 501}, status=400)
    second.call(report, spam)
    second.call(report, spam, status=409)
    other.call(report, abuse)
    assert guest.call(discussion)["records"][0]["id"] == comment_id
    assert reviewer.call(count) == baseline + 1
    pending = query(reviewer, groups, status="PENDING", current=1, size=1)
    assert pending["total"] == baseline + 1
    group = pending["records"][0]
    assert group["commentId"] == comment_id and group["articleId"] == article_id and group["articleTitle"]
    assert group["commentContent"] == comment["content"] and group["commentAuthorName"] == comment["displayName"]
    assert group["status"] == "PENDING" and group["reportCount"] == 2 and not group["commentDeleted"]
    actual = {(row["username"], row["kind"], row["description"]) for row in group["reports"]}
    assert actual == {(second.call("/api/auth/me")["username"], "SPAM", spam["description"]),
                      ("editor02", "ABUSE", abuse["description"])}
    assert all(row["createdAt"] for row in group["reports"])
    verdict = {"status": "DISMISSED", "feedback": "核对后保留评论", "lastReportId": group["lastReportId"]}
    guest.call(handle, verdict, status=401)
    second.call(handle, verdict, status=403)
    reviewer.call(handle, {**verdict, "feedback": ""}, status=400)
    reviewer.call(handle, verdict)
    assert reviewer.call(count) == baseline and guest.call(discussion)["records"][0]["id"] == comment_id
    dismissed = query(reviewer, groups, status="DISMISSED", size=1)["records"][0]
    assert dismissed["commentId"] == comment_id and dismissed["reportCount"] == 2
    assert dismissed["feedback"] == verdict["feedback"] and not dismissed["commentDeleted"]

    second.call(report, {"kind": "OTHER", "description": "新一轮的补充证据"})
    assert reviewer.call(count) == baseline + 1
    active = query(reviewer, groups, status="PENDING", size=1)["records"][0]
    resolved = {"status": "RESOLVED", "feedback": "补充证据核实后删除评论",
                "lastReportId": active["lastReportId"]}
    reviewer.call(handle, resolved)
    reviewer.call(handle, resolved, status=409)
    assert reviewer.call(count) == baseline
    group = query(reviewer, groups, status="RESOLVED", size=1)["records"][0]
    assert group["commentId"] == comment_id and group["reportCount"] == 1 and group["commentDeleted"]
    assert group["feedback"] == resolved["feedback"] and group["handledAt"] and group["reviewer"] == "reviewer01"
    assert all(row["id"] != comment_id for row in guest.call(discussion)["records"])
    second.call(report, spam, status=404)
    assert any("违规评论已删除" in row["message"] for row in second.call("/api/me/notifications")["records"])


def verify_deactivation(reader, reviewer, guest, origin, name, email, password, display_name, authored, demo_enabled):
    article_id, draft_id, pending_id = authored
    article = f"/api/articles/{article_id}"
    portal = "/api/editor-applications"
    reader.call(portal, {"reason": "撤销资格后旧答卷不可复用"}, status=400)
    started = reader.call(portal + "/quiz/start", method="POST")
    answers = {str(item["id"]): DEMO_QUIZ_ANSWERS[item["question"]] for item in started["questions"]}
    reader.call(portal + "/quiz/submit", {"attemptId": started["attemptId"], "answers": answers})
    application = reader.call(portal, {"reason": "注销时关闭待审申请"}, status=201)
    second_session = Client(origin)
    second_session.login(name, password)
    if demo_enabled:
        email_session = Client(origin)
        verification = email_session.call("/api/auth/email/login/code", {"email": email})
    deactivate = "/api/auth/deactivate"
    guest.call(deactivate, {"password": password}, status=401)
    reader.call(deactivate, {"password": "wrong"}, status=400)
    assert reader.call("/api/auth/me")["authenticated"] and guest.call(article)["authorName"] == display_name
    reader.call(deactivate, {"password": password})
    assert not reader.call("/api/auth/me")["authenticated"]
    second_session.call("/api/auth/profile", status=401)
    assert not second_session.call("/api/auth/me")["authenticated"]
    reader.call("/api/auth/login", {"username": name, "password": password}, status=401)
    reader.call("/api/auth/login", {"username": email, "password": password}, status=401)
    if demo_enabled:
        email_session.call("/api/auth/email/login", {"email": email, "code": verification["code"]}, status=404)
        email_session.call("/api/auth/email/login/code", {"email": email}, status=404)
        assert not email_session.call("/api/auth/me")["authenticated"]

    anonymous = "已注销用户"
    public = guest.call(article)
    assert public["authorName"] == anonymous and public["version"] == 2 and public["body"] == "保留修订后的正文"
    versions = guest.call(article + "/versions")
    assert [(row["version"], row["authorName"]) for row in versions] == [(2, anonymous), (1, anonymous)]
    assert guest.call(article + "/versions/1")["body"] == "保留正文"
    comment = guest.call(article + "/comments")["records"][0]
    assert comment["displayName"] == anonymous and comment["content"] == "注销后保留此评论"
    assert not query(guest, "/api/articles/recent-changes", author=display_name)["records"]
    for submission_id in (draft_id, pending_id):
        reviewer.call(f"/api/articles/{submission_id}/approve", method="POST", status=404)
    rows = query(reviewer, portal, status="WITHDRAWN", q=name)["records"]
    closed = next(row for row in rows if row["id"] == application["id"])
    assert closed["displayName"] == anonymous and closed["status"] == "WITHDRAWN"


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
    search_rows = query(guest, "/api/articles/page", q=duplicate["title"])["records"]
    assert search_rows[0]["id"] == article_id and search_rows[0]["matchField"] == "ALIASES"
    assert all(row["id"] != old_id for row in search_rows)
    recent = query(guest, "/api/articles/recent-changes", categoryId=root["id"], size=50)["records"]
    assert recent and {row["articleId"] for row in recent} == {article_id}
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
