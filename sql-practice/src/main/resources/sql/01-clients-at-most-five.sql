select c.id as client_id, c.name, count(a.id) as accounts
from bank_client c
left join bank_account a on a.client_id = c.id
group by c.id, c.name
having count(a.id) <= 5
order by c.id
