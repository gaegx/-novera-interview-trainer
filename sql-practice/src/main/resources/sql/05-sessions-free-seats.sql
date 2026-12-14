-- exercise
-- Сеансы, где остались свободные места, включая сеансы без билетов. Проданные полностью не показывать.
-- movie_session(id, title, capacity), movie_ticket(id, session_id)
-- колонки: session_id, title, free_seats
select null::int as session_id, null::text as title, null::int as free_seats where false
