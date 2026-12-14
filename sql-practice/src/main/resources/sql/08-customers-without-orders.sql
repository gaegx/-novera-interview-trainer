-- exercise
-- Покупатели без заказов. В shop_order.client_id бывает NULL: NOT IN здесь молча вернёт пусто.
-- shop_customer(id, name), shop_order(id, client_id)
-- колонки: client_id, name
select null::int as client_id, null::text as name where false
