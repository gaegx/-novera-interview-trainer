select email, count(*) as copies
from person_email
group by email
having count(*) > 1
order by email
