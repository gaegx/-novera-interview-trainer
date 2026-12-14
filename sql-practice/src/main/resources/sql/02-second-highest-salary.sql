select distinct salary
from (
    select salary, dense_rank() over (order by salary desc) as rnk
    from salary_employee
    where salary is not null
) ranked
where rnk = 2
