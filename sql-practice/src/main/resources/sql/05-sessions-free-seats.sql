select s.id as session_id, s.title, s.capacity - count(t.id) as free_seats
from movie_session s
left join movie_ticket t on t.session_id = s.id
group by s.id, s.title, s.capacity
having s.capacity - count(t.id) > 0
order by s.id
