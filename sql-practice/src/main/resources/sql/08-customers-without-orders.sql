select c.id as client_id, c.name
from shop_customer c
where not exists (
    select 1 from shop_order o where o.client_id = c.id
)
order by c.id
