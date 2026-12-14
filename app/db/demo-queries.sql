SELECT username, email, full_name, role, status, left(password_hash, 14) AS hash_start, created_at
FROM app_user ORDER BY created_at;

SELECT r.business_key, r.status, r.title, u.username AS customer, r.created_at
FROM rental_request r LEFT JOIN app_user u ON u.id = r.customer_id
ORDER BY r.created_at DESC;

SELECT status, count(*) FROM rental_request GROUP BY status ORDER BY status;

SELECT g.created_at, t.username AS user_name, g.old_role, g.new_role, m.username AS granted_by
FROM role_grant g
JOIN app_user t ON t.id = g.user_id
LEFT JOIN app_user m ON m.id = g.granted_by
ORDER BY g.created_at DESC;
