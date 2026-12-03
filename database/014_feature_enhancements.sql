USE simple_wiki;

ALTER TABLE article_versions
    ADD author_username VARCHAR(64) NULL AFTER author_name;

CREATE TABLE editor_quiz_questions (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    topic VARCHAR(64) NOT NULL,
    question VARCHAR(500) NOT NULL,
    option_a VARCHAR(500) NOT NULL,
    option_b VARCHAR(500) NOT NULL,
    option_c VARCHAR(500) NOT NULL,
    option_d VARCHAR(500) NOT NULL,
    correct_option CHAR(1) NOT NULL,
    explanation VARCHAR(500) NOT NULL,
    is_active TINYINT(1) NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

INSERT INTO editor_quiz_questions
    (topic, question, option_a, option_b, option_c, option_d, correct_option, explanation)
VALUES
    ('客观中立性', '一项政策的效果存在争议，多份可靠来源给出了不同结论。怎样写最合适？',
     '采用编辑者最认同的结论', '说明各主要结论及其依据，并按来源中的重要性分配篇幅',
     '让每种说法占完全相同的篇幅', '只记录支持政策的观点',
     'B', '中立要求准确归属有据的观点，并根据其在可靠来源中的分量组织篇幅。'),
    ('客观中立性', '词条草稿称某产品是「业界最出色的选择」。怎样修改？',
     '改为「无可争议的领先产品」', '在原句后添加厂商广告链接', '改为「被不少人认为很优秀」',
     '用有来源的可核实事实替代评价，必要时明确评价者',
     'D', '宣传性和主观措辞应改成可核实的描述，有意义的评价要明确出处。'),
    ('客观中立性', '大量专业资料支持某项共识，少量来源介绍一个边缘观点。应如何呈现？',
     '以专业共识为主，若边缘观点确有相关性则注明其分量与来源', '将两种说法并列为同等认可的理论',
     '根据网上投票决定主流观点', '只要有争议就删除整个主题',
     'A', '中立叙述应反映可靠来源对各观点的实际重视程度。'),
    ('可靠信息来源', '为一项有争议的医疗统计寻找出处，以下哪个最适合优先核实？',
     '营销账号的转述', '没有附原文的聊天截图', '说明数据定义和方法且可查验的专业机构统计报告', '匿名论坛的汇总帖',
     'C', '可查验的方法、口径和原始出处有助于判断数据是否支持词条陈述。'),
    ('可靠信息来源', '某公司官网声称其市场份额全国第一。如何确认这一市场排名？',
     '引用该公司的招聘介绍', '查找口径和年份可核验的独立行业统计', '在句末注明来自百科编辑者判断', '用其他网站转载的同一篇公司通稿交叉验证',
     'B', '争议性或宣传性主张应优先寻找与当事方独立的来源，重复转载无法提供独立佐证。'),
    ('可靠信息来源', '一条引文的标题非常相关，但原文没有支持词条中的具体数字。应怎样处理？',
     '保留数字，因为来源主题相关', '用两个同主题链接替代', '自行推算数字并沿用该引文',
     '找到直接支持数字的可靠来源，找不到则删改该陈述',
     'D', '来源必须实际支持被引用的具体事实。编辑者自行推算和主题相关性都无法补足证据。'),
    ('版权与引用规范', '发现一篇版权保留的文章完整介绍了词条主题。哪种使用方式合适？',
     '复制全文并注明出处', '替换少量同义词后整段搬入', '按来源核实事实，用自己的结构和措辞概述并注明出处', '使用截图替代文字转载',
     'C', '事实可以用原创表述概述，标注出处也不能替代复制受保护表达所需的授权。'),
    ('版权与引用规范', '需要保留历史文件中的一句原话以便读者理解。应怎样做？',
     '在适用的引用范围内仅引必要文字，明确标注引文、出处及定位信息',
     '只放链接，不标明哪些文字属于引文', '把整页内容作为引文', '稍改原话后加引号',
     'A', '直接引用应保持原文准确，标明引用范围并提供可追查的出处。'),
    ('版权与引用规范', '一张拟配图在网络上可免费下载，但页面未说明许可。应如何处理？',
     '注明图片来源后直接上传', '缩小尺寸后上传', '截图并裁去水印后上传', '查清权利和许可，无法确认时选用许可明确的图片',
     'D', '免费下载与允许再发布是两回事，配图应符合相应许可及署名条件。'),
    ('词条格式与编辑规范', '为较长的科普词条写导语，最合适的内容是什么？',
     '编辑者写作经历', '概括主题的定义、范围和最重要的信息', '详细展开所有章节的例子', '列出全部参考链接',
     'B', '导语应让读者迅速明白词条讲什么，并用简洁语言概括核心内容。'),
    ('词条格式与编辑规范', '词条已按主题分节，需要加入同一主题的一项例外。宜怎样编辑？',
     '放入对应章节并注明依据', '在导语上方增加醒目横幅', '另起一级标题并重贴原节内容', '把整篇词条改写为问答',
     'A', '新增信息应放在语义对应的层级，便于阅读并减少重复。'),
    ('词条格式与编辑规范', '给概念首次出现处添加站内链接时，最清楚的链接文字是什么？',
     '点击此处', '了解更多', '该概念的名称', '一整段说明文字',
     'C', '链接文字应简洁地说明目标内容，方便阅读和辅助技术使用。'),
    ('重复与错误处理', '拟建词条的主题已经有成熟词条，仅名称不同。应怎样做？',
     '创建副本并继续维护两篇', '核实是同一主题后，将有据的新增内容补入原词条，并建议将别称设为别名',
     '新建一篇并在两篇之间互链', '把原词条的标题先改成自己的叫法再重写',
     'B', '同主题的信息宜集中维护，别称可通过别名帮助读者找到已有词条。'),
    ('重复与错误处理', '可靠来源证实词条中的一个年份写错，其他内容没有问题。应怎样处理？',
     '删除全文后重新投稿', '在评论中指出错误但不提交修订', '保留错误年份并把正确年份写在别名里',
     '修正该年份、补充来源，并在修订说明中概括改动',
     'D', '聚焦错误本身并记录证据，便于审核和追踪。'),
    ('重复与错误处理', '两个名称非常相似的词条分别描述不同的概念。应怎样处理？',
     '保留各自内容，通过明确导语或消歧说明帮助区分', '只保留阅读量更高的一篇',
     '仅凭标题相似将全文合并', '把两个词条的标题和导语改成完全一样',
     'A', '判断是否重复要看概念与范围，名称相似且所指不同的词条需要帮助读者区分。'),
    ('社区讨论礼仪', '另一位编辑撤回了你的更改，你认为原来的证据仍然有效。下一步最合适的是？',
     '不断恢复你的版本', '号召同伴帮忙反复修改', '说明相关证据，询问对方理由并讨论措辞', '公开评价对方的动机',
     'C', '用证据讨论内容差异并尝试达成共识，可以避免反复撤改。'),
    ('社区讨论礼仪', '讨论中有人对贡献者作人身攻击。你的回应应当是？',
     '避免回击，聚焦内容，有需要时用站内举报渠道提交情况', '反击以维护自己的立场',
     '转发对方的私人信息', '在所有相关词条下留言声讨',
     'A', '保持文明讨论，按渠道反馈攻击行为，可以减少争执并保留处理依据。'),
    ('社区讨论礼仪', '你与词条描述的组织存在雇佣关系，希望新增一条有争议的评价。应怎样做？',
     '用新账号隐藏关系后直接提交', '请同事复制同一段内容', '只使用组织自己的宣传材料',
     '说明利益关系，提供可核实的独立来源，请其他编辑评估',
     'D', '披露相关利益关系并接受独立评估，有助于社区判断来源和表述是否中立。');

CREATE TABLE editor_quiz_attempts (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    username VARCHAR(64) NOT NULL,
    question_ids VARCHAR(200) NOT NULL,
    score INT NULL,
    passed TINYINT(1) NOT NULL DEFAULT 0,
    submitted_at DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_quiz_attempts_user (username, id)
) ENGINE=InnoDB;

ALTER TABLE editor_applications
    ADD quiz_attempt_id BIGINT NULL,
    ADD quiz_score INT NULL,
    ADD quiz_passed_at DATETIME NULL;

CREATE TABLE comment_reports (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    comment_id BIGINT NOT NULL,
    username VARCHAR(64) NOT NULL,
    kind ENUM('SPAM','ABUSE','MISINFO','RIGHTS','OTHER') NOT NULL,
    description VARCHAR(500) NOT NULL,
    status ENUM('PENDING','RESOLVED','DISMISSED') NOT NULL DEFAULT 'PENDING',
    reviewer VARCHAR(64) NULL,
    feedback VARCHAR(500) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    handled_at DATETIME NULL,
    -- 同一次处理使用首条举报的 ID，避免同一秒内的独立处理被错误合并。
    handle_batch_id BIGINT NULL,
    KEY idx_comment_reports_comment_status (comment_id, status),
    KEY idx_comment_reports_user_comment (username, comment_id, status),
    KEY idx_comment_reports_status_id (status, id)
) ENGINE=InnoDB;
