select id, dept, salary
from (
    select id, dept, salary,
           row_number() over (partition by dept order by salary desc, id) as rn
    from dept_employee
) ranked
where rn <= 2
order by dept, rn
