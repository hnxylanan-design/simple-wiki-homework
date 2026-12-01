USE simple_wiki;

-- 首版提交流转演示数据（需在 002_articles_workflow.sql 之后执行，支持重复执行不插重）

INSERT INTO articles (slug, title, summary, body, status, author_username, author_name, reviewer_username, reviewer_name, reviewed_at)
SELECT 'photosynthesis',
       '光合作用',
       '绿色植物、藻类及部分细菌利用光能，将二氧化碳和水转化为有机物并释放氧气的过程。',
       '光合作用主要在植物细胞的叶绿体中进行，通常分为光反应和暗反应（碳固定）两个阶段。它是地球生物圈能量流转与碳氧循环的基础。',
       'PUBLISHED',
       'editor01', '词条编辑01',
       'reviewer01', '内容审核01',
       NOW()
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE slug = 'photosynthesis' OR title = '光合作用');

INSERT INTO articles (slug, title, summary, body, status, author_username, author_name, reviewer_username, reviewer_name, reviewed_at)
SELECT 'newtons-first-law',
       '牛顿第一定律',
       '任何物体在不受外力或所受合外力为零时，总保持静止状态或匀速直线运动状态。',
       '牛顿第一定律又称惯性定律，由艾萨克·牛顿在《自然哲学的数学原理》中提出。该定律揭示了力不是维持物体运动的原因，而是改变物体运动状态的原因。',
       'PUBLISHED',
       'editor02', '词条编辑02',
       'reviewer01', '内容审核01',
       NOW()
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE slug = 'newtons-first-law' OR title = '牛顿第一定律');

INSERT INTO articles (slug, title, summary, body, status, author_username, author_name)
SELECT 'cell-respiration',
       '细胞呼吸',
       '细胞内将葡萄糖等有机物逐步氧化分解并释放能量、合成 ATP 的代谢过程。',
       '细胞呼吸可分为有氧呼吸与无氧呼吸两种类型。有氧呼吸主要在线粒体中完成，为细胞生命活动提供直接能源。',
       'PENDING',
       'editor01', '词条编辑01'
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE slug = 'cell-respiration' OR title = '细胞呼吸');

INSERT INTO articles (slug, title, summary, body, status, author_username, author_name)
SELECT 'electromagnetic-induction',
       '电磁感应',
       '当穿过闭合导体回路的磁通量发生变化时，回路中产生感应电流的现象。',
       '电磁感应现象由英国物理学家迈克尔·法拉第于 1831 年发现，是发电机、变压器等现代电力设备工作的理论基础。',
       'PENDING',
       'editor02', '词条编辑02'
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE slug = 'electromagnetic-induction' OR title = '电磁感应');

INSERT INTO articles (slug, title, summary, body, status, author_username, author_name, reviewer_username, reviewer_name, reject_reason, reviewed_at)
SELECT 'quantum-mechanics-draft',
       '量子力学基础',
       '研究微观粒子运动规律的物理学分支。',
       '待补充。',
       'REJECTED',
       'editor01', '词条编辑01',
       'reviewer01', '内容审核01',
       '正文过于简略，请补充波粒二象性、不确定性原理等基本概念后再提交。',
       NOW()
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE slug = 'quantum-mechanics-draft' OR title = '量子力学基础');
