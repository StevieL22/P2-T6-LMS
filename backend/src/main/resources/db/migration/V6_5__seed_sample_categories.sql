INSERT INTO monolith.category (name, description)
SELECT sample.name, sample.description
FROM (VALUES
    ('Programming', 'Software development, programming languages, and computer science.'),
    ('Data Science', 'Data analysis, databases, statistics, and machine learning.'),
    ('Professional Development', 'Communication, leadership, and workplace skills.')
) AS sample(name, description)
WHERE NOT EXISTS (
    SELECT 1
    FROM monolith.category existing
    WHERE existing.name = sample.name
);
