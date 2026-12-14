with marked as (
    select user_id,
           day,
           day - (row_number() over (partition by user_id order by day))::int as grp
    from login_day
)
select user_id, min(day) as start_day, max(day) as end_day, count(*) as days
from marked
group by user_id, grp
order by user_id, start_day
