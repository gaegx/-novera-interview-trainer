select id, account_id, amount,
       sum(amount) over (
           partition by account_id
           order by id
           rows between unbounded preceding and current row
       ) as balance
from ledger_entry
order by account_id, id
