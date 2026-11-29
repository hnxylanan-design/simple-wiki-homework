USE simple_wiki;

INSERT INTO articles (slug, title, summary, body, status)
SELECT 'transpiration', '蒸腾作用', '植物中的水分以水蒸气形式散失到外界的过程。',
       '植物叶片上的气孔是水蒸气离开的主要通道。根吸收的水沿茎向上运输，其中一部分最终从叶片散失。',
       'PUBLISHED'
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE slug = 'transpiration');
