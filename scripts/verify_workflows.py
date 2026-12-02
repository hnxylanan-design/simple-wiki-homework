"""Exercise the deployed wiki with independent cookie sessions on a demo database."""
import argparse
import json
import time
import urllib.error
import urllib.request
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


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--origin", default="http://127.0.0.1:8080")
    args = parser.parse_args()
    phase_one(args.origin)


if __name__ == "__main__":
    main()
