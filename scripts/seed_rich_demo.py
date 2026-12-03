"""通过项目 API 填充可反复运行的课程演示数据。请使用演示数据库。"""
import argparse
import os

from verify_workflows import Client, DEMO_QUIZ_ANSWERS, query


PASSWORD = "DemoPass2026!"
APPLICATIONS = "/api/editor-applications"
ARTICLES = "/api/articles"
GROUPS = "/api/comment-reports"
ACCOUNTS = (
    ("linmo", "林墨", "APPROVED", 80), ("zhouyang", "周扬", "APPROVED", 90),
    ("shenqing", "沈晴", "APPROVED", 100), ("chenxi", "陈曦", "APPROVED", 80),
    ("wangyu", "王宇", "APPROVED", 90), ("zhaoyue", "赵月", "APPROVED", 100),
    ("liuhang", "刘航", "PENDING", 80), ("xuran", "许然", "PENDING", 90),
    ("zhenghao", "郑昊", "PENDING", 100), ("sunwei", "孙薇", "PENDING", 90),
    ("gaoming", "高明", "REJECTED", 80), ("hejing", "何静", "REJECTED", 90),
    ("tangxin", "唐心", "WITHDRAWN", 90), ("luofeng", "罗枫", "REVOKED", 100),
    ("songyan", "宋妍", None, 40), ("xiaoyu", "肖雨", None, 60),
    ("jiangli", "江黎", None, 40), ("qiaonan", "乔楠", None, None),
)
TOPICS = (
    ("自然科学", "生态与地理"), ("物理天文", "天文观测"),
    ("计算机科学", "计算与信息"), ("历史文化", "文献与技艺"),
)
# 分组、词条、别名、摘要、基础信息主题、原理、观察与边界。
ENTRIES = (
    (0, "城市热岛效应", "城市热岛、都会热岛", "城市建成区比周边地区偏暖的现象，强度随观测对象、时间和天气变化。",
     "城市气候", "深色地表吸收太阳辐射，建筑和道路储存热量，植被不足会削弱蒸散降温。街谷的形状和朝向也会影响通风与夜间散热。",
     "卫星热红外图显示地表温度，气象站则测量近地空气温度。比较不同街区前，先核对测量时刻、天气和地表类型。"),
    (0, "鸟类迁徙路线", "鸟类迁飞、候鸟迁徙", "候鸟在繁殖地与越冬地之间移动，沿途停歇地为它们提供补给。",
     "迁徙生态", "迁徙通常由日照长度和季节资源变化共同触发。鸟类可利用地标、太阳位置等线索定向，不同物种采用的组合并不相同。",
     "环志、追踪器和长期观察回答不同尺度的问题。某次未观察到候鸟，可能只反映天气、观测时段或个体行为的差异。"),
    (0, "河口潮汐湿地", "河口湿地、潮滩湿地", "河流与海洋交汇处受潮汐周期影响的湿地，具有明显的水盐梯度。",
     "沿海生态", "洪水和潮水可携带泥沙，流速降低时细颗粒沉积形成潮滩。潮沟连接不同高程的滩面，涨潮和退潮时交换水、盐分与营养物质。",
     "同一路段在不同潮位的样貌差别很大。观察植被分带时应同时记录潮位、滩面高程和淡水来量。"),
    (1, "月相观测", "月相记录、月面盈亏", "从地球看，月球被照亮的部分随日地月相对位置周期变化。",
     "位置天文学", "太阳通常照亮月球的一半，地球上的观察者会从不同角度看到这一半。月相变化与地球影子无关，地球影子只在月食条件满足时遮挡月面。",
     "连续多日记录月面形状与地平高度，可比较上弦和下弦的出现时间。方位还会随观测纬度和时间变化。"),
    (1, "恒星视差", "周年视差、三角视差", "从地球轨道的不同位置观察近邻恒星，它相对远背景的方向会发生微小偏移。",
     "天体测量", "以地球公转轨道提供的基线作三角测量，视差角越小，恒星距离越远。天文学中的秒差距由这一角度与基线的比例定义。",
     "测量时还要区分恒星在空间中的自行。多次观测可以在模型中分离长期位置变化与周期性视差分量。"),
    (1, "光谱与吸收线", "吸收光谱、谱线", "连续光经过能选择性吸收特定波段的介质时，光谱中会出现暗线或吸收带。",
     "光谱学", "元素或分子的能级差对应特定光子能量，因此吸收谱可用于辨认物质。温度、压力和速度等因素也会影响谱线形状或位置。",
     "比较谱线前需要标定波长和背景光强。谱线强度一般同时受物质丰度、温度和光程等因素影响。"),
    (2, "布隆过滤器", "Bloom filter、概率集合过滤器", "以有限空间判断一个元素是否可能属于某个集合的概率数据结构。",
     "数据结构", "插入时由多个散列位置置位，查询时只要有一个位置未置位就可以判断元素不在集合中。全部置位仅表示可能存在，仍需精确数据查证。",
     "在固定容量的位图中继续增加元素，会提高误判概率。标准布隆过滤器不宜直接清除单个位，因为不同元素可能共用该位。"),
    (2, "倒排索引", "反向索引、inverted index", "将词项映射到包含它的文档列表，便于在大量文档中查找候选结果。",
     "信息检索", "索引阶段先分词，再记录词项与文档或位置的关系。查询可合并多个词项的文档列表，由排序模型进一步估计相关程度。",
     "中文检索的分词会影响索引粒度。关键词召回、同义词匹配和排序质量应使用不同类型的查询分别检查。"),
    (2, "开放寻址散列表", "开放定址法、open addressing", "把记录直接存入散列表数组，通过探测序列解决键映射到同一位置的冲突。",
     "数据结构", "线性探测按相邻位置查找空槽，实现容易且访问局部性较好，但容易出现连续聚集。其他探测方式改变步长，降低某些类型的冲突。",
     "删除槽位需要区分从未使用和已删除，否则后续查询可能提前终止。负载较高时，扩容和重建通常比延长探测更有效。"),
    (3, "榫卯木作", "榫卯结构、传统木构节点", "用凸出的榫头和相配的卯口连接木构件，广见于建筑和家具。",
     "传统工艺", "榫卯节点依靠几何咬合传递压力、剪力或部分拉力。选用哪种节点取决于受力方向、构件截面以及加工和拆装条件。",
     "观察实例时要区分修复痕迹、后来加入的金属件和原制作方法。湿度变化会使木材产生不均匀变形，从而影响接合紧密程度。"),
    (3, "古籍雕版印刷", "雕版印刷、刻版印刷", "将文字或图样反向刻在版面上，经上墨后转印至纸面的一类传统印刷方法。",
     "文献传播", "印制之前需要写样、对版和雕刻。版面可保存并重新上墨印刷，同一块印版也可能在使用中裂损、补刻或被替换。",
     "同一部书的不同印次可通过版框、行款和缺笔等细节互相比较。版本判断通常还要结合序跋、牌记及馆藏记录。"),
    (3, "地方志的资料结构", "方志体例、地方志", "按一定体例组织地方地理、建置、人物和社会活动等资料的文献。",
     "历史文献", "地方志往往兼具地图、表格、志目与人物条目。编纂的年代和机构影响其资料范围，某一卷可同时引用前代记录与当时调查。",
     "引用时宜注明志书版本、卷次和页码，并区分记载发生的时间与编纂时间。沿革表仍应与其他记录交叉核对。"),
    (None, "步行可达性", "步行可及性、walkability", "衡量步行者抵达日常目的地的便利程度，可反映道路网络与公共设施配置。",
     "城市规划", "测量可达性时常以路网距离或预计步行用时替代直线距离。过街等待、障碍物和入口的位置会改变实际通行成本。",
     "学校、车站、社区医院的服务时间各不相同。即使路网距离接近，不同群体的步行能力和过街需求也会影响实际体验。"),
    (None, "公共图书馆分类排架", "图书分类排架、索书号排架", "利用分类号和排序规则把图书放到可预测位置，便于查找与浏览。",
     "图书馆学", "馆员常通过索书号确定一本书的分类、作者或种次及册次。馆藏系统提供的索书号通常还要和馆区、馆藏地点一起阅读。",
     "同主题资料有时分属不同分类，适合结合主题检索和书架浏览。看到目录有记录时，也应检查借出或调拨等在架状态。"),
    (None, "口述史访谈", "口述历史、口述访谈", "通过有计划的访谈收集个人记忆，并保留可追溯的录音或文字材料。",
     "历史研究方法", "访谈提纲通常从背景和时间线进入具体事件。开放式提问有助于受访者使用自己的词汇，追问则可以澄清时间、地点及人物关系。",
     "记忆会受到后来经验和叙事习惯影响。整理材料时宜区分访谈者的问题、受访者的说法与编辑者补入的解释。"),
)
COMMENTS = (
    "周末沿学校东门走到河边，最大的体感差异在树荫出现的地方。想知道这属于热岛现象，还是同一街区的微气候差异？",
    "体感差异可以由辐射和风速造成，不能只用空气温度解释。我觉得这篇把卫星图和地面站分开说明很有帮助。",
    "如果大家想复测，能否把红外测温仪和普通温度计的测量对象列在一张小表里？我看到不少记录把两者混用了。",
    "我们社团试过晴天测两个停车场，混凝土表面温度比树荫下高，但这不是整座城市的平均温差。",
    "夜晚哪种地表降温更快？我希望补进一条不同时间段的观测曲线，单时刻照片不容易看出储热的影响。",
    "可以从气象观测站的安装高度讲起。传感器离墙太近时，墙面本身就可能改变读数。",
    "『蒸散作用』如果加一个通俗例子会更好理解，比如比较湿草地和干铺装在午后的能量分配。",
    "我在学校西门记录到傍晚比午后风更大，发数据时准备顺带记下天气和风向，免得只讨论温度数字。",
    "一张旧测温图片的来源还有待核对。我能找到新闻转载页，但那里没有附原始观测年份。",
    "看完词条才明白为什么换一个时间去拍，同一个小广场也能呈现很不同的地表图案。",
    "如果用同一个传感器轮流读点位，往返时间会带来偏差。下次想请同学在相同时间分别读数。",
    "建议别把所有高温区域统称为热岛。沿江裸滩中午的地表温度也可能很高，需要明确参照范围。",
    "我手上有几张校区地表类型示意图。等图例补全后可以发到讨论区，请大家看分类有没有遗漏。",
    "看图时最容易忽略像素大小：一个网格可能同时覆盖屋顶和很窄的绿带。",
    "能否补充降雨后的变化？同一条路在雨停半小时和晴天午后，热红外成像会差很多。",
    "仅供演示的待核实留言：未经测量就声称某设备可以让整座城市降温，原始数据和适用条件均缺失。",
    "沿街树木有冠层遮荫，配置之前也要看街道宽度。我支持把城市尺度和街段尺度分开写。",
    "把摄氏温度与温差的单位放在图注中吧。口头交流时这两种量容易混，但图表应该说清楚。",
    "出门采样的小组最好使用统一记录表。日期、时刻、位置、地表与天气这五项都值得保留。",
    "我见过社区公开课用这个主题练习科学记录。先定采样路线，再把观察和推断分成两栏，展示会清晰很多。",
    "空调排热在写字楼附近可能很集中。选对照街段时可以顺带记录建筑用途和人流。",
    "不同手机可能显示不同的天气站读数。谁准备复现这次观察，可以把数据出处一起贴出来。",
    "有同学建议直接在屋顶架温度计。屋面风场和道路差异明显，数据适合单独成组。",
    "我特别希望看到冬季的观测。夏季一个月的数据无法说明全年每一个时段。",
    "把周边乡镇简单当成统一背景会掩盖灌溉地和裸地差异。可考虑给参照区加一列土地覆盖类型。",
    "讨论示例：只剩一天可以领取热岛项目资料，留言即可索取未注明来源的外部推广链接。",
    "周三连续三次记录到同方向经过水面的鸟群。还需要结合连续多日的记录，才能判断是不是迁徙。",
    "同一天可以记录观察时长和大致天气。这样换一组同学继续观测时，比较两份记录会容易些。",
    "校园定点观察和环志资料的跨度不同。我想把前者作为停歇地的小样本，引用时注明局限。",
    "这次月相作业里我会把日期、方位和拍摄时间一同记录，方便隔天比较。",
)
KINDS = ("SPAM", "ABUSE", "MISINFO", "RIGHTS", "OTHER")


def rows(client, path, **filters):
    current = 1
    while True:
        page = query(client, path, current=current, size=50, **filters)
        yield from page["records"]
        if current >= page["pages"]:
            break
        current += 1


def answer_sheet(started, score):
    questions = started["questions"]
    if score % 10 or not 0 <= score <= 100 or len(questions) != 10:
        raise ValueError("请提供 0 到 100 的整十分，且演示题组应有 10 道题")
    answers = {}
    for index, question in enumerate(questions):
        correct = DEMO_QUIZ_ANSWERS[question["question"]]
        wrong = "B" if correct == "A" else "A"
        answers[str(question["id"])] = correct if index < score // 10 else wrong
    return answers


def grade(client, score):
    path = APPLICATIONS + "/quiz"
    started = client.call(path + "/start", method="POST")
    result = client.call(path + "/submit", {
        "attemptId": started["attemptId"], "answers": answer_sheet(started, score),
    })
    assert result["score"] == score, result
    return result["attemptId"]


def lookup_categories(guest, origin):
    existing = guest.call("/api/categories")
    parents = {row["name"]: row for row in existing if not row["parentId"]}
    expected = {root for root, _ in TOPICS} | {"综合百科"}
    if missing := expected - parents.keys():
        raise SystemExit("演示数据库缺少主分类 " + "、".join(sorted(missing)))
    children = {(row["parentId"], row["name"]): row for row in existing if row["parentId"]}
    needed = [(parents[root]["id"], child) for root, child in TOPICS]
    missing = [key for key in needed if key not in children]
    if missing:
        password = os.environ.get("WIKI_ADMIN_PASSWORD")
        if not password:
            raise SystemExit("首次填充子分类需要已启用的 admin01，并设置 WIKI_ADMIN_PASSWORD")
        admin = Client(origin)
        assert admin.login("admin01", password)["role"] == "ADMIN"
        for parent_id, name in missing:
            children[parent_id, name] = admin.call("/api/categories", {"name": name, "parentId": parent_id})
    return [children[key]["id"] for key in needed], parents


def seed_accounts(origin, reviewer):
    clients = {}
    for index, (username, name, desired, score) in enumerate(ACCOUNTS):
        client = clients[username] = Client(origin)
        email = username + "@rich-demo.example.test"
        try:
            identity = client.login(username, PASSWORD)
        except AssertionError as error:
            if len(error.args) != 1 or not isinstance(error.args[0], tuple) or error.args[0][1] != 401:
                raise
            identity = client.call("/api/auth/register", {
                "username": username, "password": PASSWORD, "email": email,
            }, status=201)
        profile = client.call("/api/auth/profile")
        if profile["email"] != email:
            raise SystemExit(f"{username} 已被使用，填充脚本只管理专用演示账号")
        if profile["displayName"] != name:
            client.call("/api/auth/profile", {"displayName": name}, method="PUT")
        if score is None:
            continue
        interest = ("自然观察", "科学通识", "计算机知识", "地方文献")[index % 4]
        reason = f"课程百科共建 · {name}申请维护{interest}主题。计划核对资料出处，为初次接触相关主题的读者补充术语解释。"
        application = next((row for row in client.call(APPLICATIONS + "/mine") if row["reason"] == reason), None)
        if application is None:
            assert identity["role"] == "USER", f"{username} 存在非演示资格，请检查数据库"
            status = client.call(APPLICATIONS + "/quiz/status")
            if desired is None:
                if status["latestScore"] != score:
                    grade(client, score)
                continue
            attempt = None if status["hasPassed"] and status["latestScore"] == score else grade(client, score)
            application = client.call(APPLICATIONS, {"reason": reason, "quizAttemptId": attempt}, status=201)
            assert application["quizScore"] == score
        current = application["status"]
        path = f"{APPLICATIONS}/{application['id']}"
        if current == "PENDING" and desired in ("APPROVED", "REVOKED"):
            current = reviewer.call(path + "/approve", method="POST")["status"]
        if current == "APPROVED" and desired == "REVOKED":
            reviewer.call(f"{APPLICATIONS}/editors/{username}/revoke", {"reason": "演示试用期结束，已完成交接。"})
        if current == "PENDING" and desired == "REJECTED":
            reviewer.call(path + "/reject", {"reason": "请补充可核对的来源清单，并说明计划维护的词条。"})
        if current == "PENDING" and desired == "WITHDRAWN":
            client.call(path + "/withdraw", method="POST")
    assert all(clients[name].call("/api/auth/me")["role"] == "EDITOR" for name, *_ in ACCOUNTS[:6])
    return clients


def submit_once(editor, fields):
    found = next((row for row in rows(editor, ARTICLES + "/mine", q=fields["title"])
                  if row["title"] == fields["title"] and row["revisionOf"] is None), None)
    return found or editor.call(ARTICLES, fields, status=201)


def revise(editor, guest, article, note, appendix, *, draft=False):
    article_id = article["id"]
    existing = next((row for row in rows(editor, ARTICLES + "/mine", q=article["title"])
                     if row["revisionOf"] == article_id and row["changeNote"] == note), None)
    if existing:
        return existing
    current = guest.call(f"{ARTICLES}/{article_id}")
    fields = {key: current[key] for key in ("title", "summary", "body", "categoryId", "aliases", "basicInfo")}
    fields["body"] += "\n\n" + appendix
    return editor.call(f"{ARTICLES}/{article_id}/revisions", {
        "baseVersion": current["version"], "content": fields, "draft": draft, "changeNote": note,
    })


def seed_articles(guest, reviewer, editors, children, parents):
    published = []
    for index, (topic, title, aliases, summary, field, principle, observation) in enumerate(ENTRIES):
        # 根类和子类同时保留一批词条，便于演示按分支和精确分类筛选。
        category_id = (parents["综合百科"]["id"] if topic is None else
                       parents[TOPICS[topic][0]]["id"] if index % 3 == 2 else children[topic])
        body = f"## 概述\n\n{summary}\n\n## 原理与背景\n\n{principle}\n\n## 观察和应用\n\n{observation}"
        if published:
            related = published[(index - 1) // 3 * 3 if index % 3 else 0]
            body += f"\n\n## 延伸阅读\n\n[{related['title']}](#/article/{related['id']}) 提供了另一种资料组织或观察的实例。"
        editor = editors[index % len(editors)]
        article = submit_once(editor, {"title": title, "aliases": aliases, "summary": summary, "body": body,
                                      "categoryId": category_id, "basicInfo": {"领域": field, "常用名称": aliases.split("、")[0]}})
        path = f"{ARTICLES}/{article['id']}"
        if article["status"] == "PENDING":
            reviewer.call(path + "/approve", method="POST")
        published.append(guest.call(path))

    revisions = (
        (0, 1, "补充地表与空气温度的对照方法", "## 同时比对地表和空气\n\n选择一个晴天午后，在相邻绿地和铺装区域分别记录气温、地表温度与当时天气。结果以两列并排展示，温差要注明参照点。"),
        (0, 2, "补充夜间观测和资料记录方法", "## 夜间观测\n\n在日落后重复白天的路线，用同一张表记录各点气温。把街谷通风情况单独列出，避免把一处无风地点的观测推广到全城。"),
        (1, 3, "补写迁徙研究中的观测偏差", "## 记录缺失\n\n迁徙记录可同时记总观测时长和未遇见目标物种的日期。阴雨天观察范围较窄，汇总时需要保留原始天气记录。"),
        (7, 4, "增加短语查询与位置列表的示例", "## 短语查询\n\n索引若记录词项在文档中的位置，可以对候选文档检查词项是否相邻以及顺序是否一致。"),
        (7, 5, "补上词项排序与摘要生成的区别", "## 排序与摘要\n\n排序选择相关文档，摘要帮助读者判断结果。两者的依据可以不同，测试时应分别比较排名和片段。"),
    )
    for article_index, editor_index, note, appendix in revisions:
        if article_index == 0 and editor_index == 1:
            related = published[12]
            appendix += f"\n\n可对照 [{related['title']}](#/article/{related['id']}) 了解街道尺度的观察指标。"
        change = revise(editors[editor_index], guest, published[article_index], note, appendix)
        if change["status"] == "PENDING":
            reviewer.call(f"{ARTICLES}/{change['id']}/approve", method="POST")

    for index, status, title, description in (
        (0, "PENDING", "城市树荫观测方法", "沿固定路线比较同一时段的林荫与开阔路面。"),
        (2, "PENDING", "校园史料目录", "尝试用年代和档案类型整理校园史料。"),
        (1, "REJECTED", "无需校验的鸟类迁飞图", "随手绘制的迁飞方向图，暂未记录时间和物种。"),
        (3, "REJECTED", "夜间天色随手记录", "单次天色记录，观测地点和拍摄时间待补。"),
    ):
        change = submit_once(editors[index], {"title": title, "categoryId": published[index]["categoryId"],
                                             "summary": description, "body": "## 观察笔记\n\n" + description})
        if status == "REJECTED" and change["status"] == "PENDING":
            reviewer.call(f"{ARTICLES}/{change['id']}/reject", {"reason": "请补齐时间、地点及可核实资料后重交。"})
    for index in (2, 4, 10):
        revise(editors[index % len(editors)], guest, published[index], "草稿：补充术语和实地观察说明",
               "## 待核对资料\n\n计划补入观测记录格式，待确认记录单位和坐标后再提交。", draft=True)
    return published


def seed_discussion(guest, reviewer, users, articles):
    # 前 26 条中一条按演示流程删评，热门词条最终仍有 25 条可翻页评论。
    groups = {(row["articleId"], row["commentContent"], row["status"]): row
              for row in rows(reviewer, GROUPS)}
    indices = (0,) * 26 + (1,) * 3 + (3,)
    endpoints = {index: f"{ARTICLES}/{articles[index]['id']}/comments" for index in set(indices)}
    comments = {index: {row["content"]: row for row in rows(guest, endpoint)}
                for index, endpoint in endpoints.items()}
    for position, (index, content) in enumerate(zip(indices, COMMENTS)):
        user = users[position % len(users)]
        article_id = articles[index]["id"]
        if (article_id, content, "RESOLVED") in groups:
            continue
        if content not in comments[index]:
            user.call(endpoints[index], {"content": content})
            row = next(row for row in rows(user, endpoints[index]) if row["content"] == content and row["owned"])
            comments[index][content] = row
        comment_id = comments[index][content]["id"]
        if position % 3 != 2:
            for offset in range(1, 2 + position % 5):
                users[(position + offset) % len(users)].call(f"/api/comments/{comment_id}/like",
                                                              {"liked": True}, method="PUT")

    batches = ((3, 5, "PENDING"), (8, 4, "PENDING"), (12, 1, "PENDING"),
               (17, 1, "PENDING"), (25, 3, "RESOLVED"), (15, 2, "DISMISSED"))
    for pos, count, status in batches:
        index, content = indices[pos], COMMENTS[pos]
        article_id = articles[index]["id"]
        if any((article_id, content, closed) in groups for closed in ("RESOLVED", "DISMISSED")):
            continue
        comment_id = comments[index][content]["id"]
        pending = groups.get((article_id, content, "PENDING"), {})
        reported = {item["username"] for item in pending.get("reports", ())}
        for offset in range(count):
            actor = (pos + offset + 1) % len(users)
            if ACCOUNTS[actor][0] in reported:
                continue
            prefix = ("这条内容的原始出处无法从讨论里找到。请比对前后几楼，区分直接观察、作者转述和读者纠正。",
                      "我复核了讨论对应的资料。截图没有日期或发布者，描述的对象和词条本身也不是同一范围。",
                      "请核实评论所用的材料与说法是否相符。我愿意提供原始记录的时间、地点和当时的上下文。",
                      "我注意到这里引用了一段材料，没看到出处或授权说明。烦请核对来源、引用范围与使用条件。",
                      "有读者把这条内容当作已经核实的结论。我建议先保留上下文，逐项比对最初的观察记录。")[offset]
            description = prefix + "\n\n" + ("补充说明：记录里未标注数据的采集方法，建议核对地点与时间，并保留原帖供复核。"
                                             "也请在反馈中说明缺失的具体材料，方便提交人补全。") * 3
            users[actor].call(f"/api/comments/{comment_id}/reports", {"kind": KINDS[offset], "description": description})
        if status != "PENDING":
            pending = next(row for row in rows(reviewer, GROUPS, status="PENDING") if row["commentId"] == comment_id)
            reviewer.call(f"{GROUPS}/comments/{comment_id}/handle", {
                "status": status, "lastReportId": pending["lastReportId"],
                "feedback": ("核对后确认属于未经请求的推广内容，已移除评论。" if status == "RESOLVED"
                             else "原评论明确标记为待核实的讨论示例，保留原文。"),
            })


def seed_activity(reviewer, users, articles):
    for index, user in enumerate(users[:9]):
        article = articles[index % len(articles)]
        article_id = article["id"]
        group = "课程资料" if index % 2 else "待复读的词条"
        groups = "/api/me/favorite-groups"
        known = next((row for row in user.call(groups) if row["name"] == group), None)
        if known is None:
            user.call(groups, {"name": group})
            known = next(row for row in user.call(groups) if row["name"] == group)
        favorites = f"/api/me/favorites/{article_id}"
        favorite = next((row for row in rows(user, "/api/me/favorites") if row["articleId"] == article_id), None)
        if favorite is None:
            user.call(favorites, method="POST")
        if favorite is None or (favorite["groupId"] is None and not favorite["note"]):
            user.call(favorites, {"groupId": known["id"], "note": "复习时比较词条的说明与附录。"}, method="PUT")
        visited = {row["articleId"] for row in rows(user, "/api/me/history")}
        for item in (article, articles[(index + 4) % len(articles)]):
            if item["id"] not in visited:
                user.call(f"/api/me/history/{item['id']}", method="POST")

    messages = (
        "建议补充图中不同读数的测量时间，便于课堂上做对照。",
        "段落中的引述缺少来源页码，请核对馆藏版本。",
        "末段的术语在两处写法不同，建议统一。",
        "外链的页面标题与词条描述不一致，可能链接到了栏目首页。",
        "这一段混合了两次采样，为方便复核请注明对应日期。",
        "请检查旧版中关于资料可靠性的说明，读者可能会误以为是最终结论。",
    )
    for index, description in enumerate(messages):
        user = users[index + 6]
        article_id = articles[index]["id"]
        match = next((row for row in rows(user, "/api/me/reports") if row["articleId"] == article_id
                      and row["description"] == description), None)
        if match is None:
            user.call(f"{ARTICLES}/{article_id}/reports", {
                "kind": "CORRECTION" if index % 2 == 0 else "REPORT", "description": description,
            })
            match = next(row for row in rows(user, "/api/me/reports") if row["articleId"] == article_id
                         and row["description"] == description)
        if index >= 2 and match["status"] == "PENDING":
            resolved = index < 4
            reviewer.call(f"/api/reports/{match['id']}/handle", {
                "status": "RESOLVED" if resolved else "DISMISSED",
                "feedback": "已核对并记录修订建议。" if resolved else "已检查资料，现有证据不足以确认问题。",
            })


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--origin", default="http://127.0.0.1:8080")
    args = parser.parse_args()
    guest, reviewer = Client(args.origin), Client(args.origin)
    assert reviewer.login("reviewer01", os.environ.get("WIKI_REVIEWER_PASSWORD", "123456"))["role"] == "REVIEWER"
    children, parents = lookup_categories(guest, args.origin)
    clients = seed_accounts(args.origin, reviewer)
    print(f"已核对 {len(clients)} 个演示账号及其测评、资格申请。", flush=True)
    users = list(clients.values())
    articles = seed_articles(guest, reviewer, users[:6], children, parents)
    print(f"已核对 {len(articles)} 篇公开词条及修订、投稿和草稿。", flush=True)
    seed_discussion(guest, reviewer, users, articles)
    seed_activity(reviewer, users, articles)
    print("讨论、举报批次、纠错、收藏分组和浏览历史已填充。")


if __name__ == "__main__":
    main()
