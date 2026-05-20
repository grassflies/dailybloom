import os
import json
import logging
import threading
import psycopg2
import ollama
from flask import Flask, request, jsonify, Response, stream_with_context
from psycopg2.extras import RealDictCursor
from datetime import date, datetime, timedelta

_RAW_WINDOW = 10     # recent messages always passed verbatim to the model
_SUMMARY_EVERY = 20  # regenerate summary after every N total messages
_MODEL = 'gemma4:latest'
_FALLBACK = "죄송해요, 지금은 응답하기 어려워요. 잠시 후 다시 시도해 주세요."

def get_conn_obj():
    return psycopg2.connect(
        host=os.environ['POSTGRES_HOST'],
        dbname=os.environ['POSTGRES_DB'],
        user=os.environ['POSTGRES_USER'],
        password=os.environ['POSTGRES_PASSWORD']
    )

app = Flask(__name__)

@app.route('/')
def welcome():
    return jsonify({"message": "Welcome to DailyBloom!"}), 200

@app.route('/add-user', methods=['POST'])
def add_user():
    data = request.get_json()
    
    with get_conn_obj() as conn:
        with conn.cursor(cursor_factory=RealDictCursor) as curs:
            try:
                curs.execute("INSERT INTO users (email, username, password) VALUES (%s, %s, %s) RETURNING *", (data['email'], data['username'], data['password']))
                result = curs.fetchone()
                conn.commit()
            except Exception:
                conn.rollback()
                return jsonify({"status": -1}), 500

    return jsonify({"status": 0, "user": dict(result)}), 200

@app.route('/find-user', methods=['POST'])
def find_user():
    data = request.get_json()
    
    with get_conn_obj() as conn:
        with conn.cursor(cursor_factory=RealDictCursor) as curs:
            curs.execute("SELECT * FROM users WHERE email = %s AND password = %s", (data['email'], data['password']))
            result = curs.fetchone()
            
    if not result:
        return jsonify({"status": -1}), 500
    return jsonify({"status": 0, "user": dict(result)}), 200

def get_or_create_todays_checklist(curs, user_id):
    today = date.today()
    curs.execute(
        "INSERT INTO checklists (user_id, date) VALUES (%s, %s) ON CONFLICT (user_id, date) DO UPDATE SET date = EXCLUDED.date RETURNING id",
        (user_id, today)
    )
    return curs.fetchone()['id']

def add_todays_entry_if_scheduled(curs, user_id, habit_id, schedule):
    if date.today().weekday() in schedule:
        checklist_id = get_or_create_todays_checklist(curs, user_id)
        curs.execute(
            "INSERT INTO checklist_entries (checklist_id, habit_id) VALUES (%s, %s) ON CONFLICT DO NOTHING",
            (checklist_id, habit_id)
        )

def remove_todays_entry_if_unchecked(curs, habit_id):
    today = date.today()
    curs.execute(
        """
        DELETE FROM checklist_entries
        WHERE habit_id = %s
          AND checked = FALSE
          AND checklist_id IN (SELECT id FROM checklists WHERE date = %s)
        """,
        (habit_id, today)
    )


@app.route('/add-habit', methods=['POST'])
def add_habit():
    data = request.get_json()

    with get_conn_obj() as conn:
        with conn.cursor(cursor_factory=RealDictCursor) as curs:
            try:
                curs.execute(
                    "INSERT INTO habits (user_id, name, description, schedule) VALUES (%s, %s, %s, %s::int[]) RETURNING *",
                    (data['user_id'], data['name'], data['description'], data['schedule'])
                )
                result = curs.fetchone()
                add_todays_entry_if_scheduled(curs, data['user_id'], result['id'], data['schedule'])
                conn.commit()
            except Exception:
                conn.rollback()
                return jsonify({"status": -1}), 500

    return jsonify({"status": 0, "habit": dict(result)}), 200


@app.route('/edit-habit', methods=['POST'])
def edit_habit():
    data = request.get_json()

    with get_conn_obj() as conn:
        with conn.cursor(cursor_factory=RealDictCursor) as curs:
            try:
                curs.execute(
                    "UPDATE habits SET deleted_at = %s WHERE id = %s",
                    (datetime.now(), data['id'])
                )
                remove_todays_entry_if_unchecked(curs, data['id'])
                curs.execute(
                    "INSERT INTO habits (user_id, name, description, schedule) VALUES (%s, %s, %s, %s::int[]) RETURNING *",
                    (data['user_id'], data['name'], data['description'], data['schedule'])
                )
                result = curs.fetchone()
                add_todays_entry_if_scheduled(curs, data['user_id'], result['id'], data['schedule'])
                conn.commit()
            except Exception:
                conn.rollback()
                return jsonify({"status": -1}), 500

    return jsonify({"status": 0, "habit": dict(result)}), 200


@app.route('/remove-habit', methods=['POST'])
def remove_habit():
    data = request.get_json()

    with get_conn_obj() as conn:
        with conn.cursor(cursor_factory=RealDictCursor) as curs:
            try:
                curs.execute(
                    "UPDATE habits SET deleted_at = %s WHERE id = %s RETURNING *",
                    (datetime.now(), data['id'])
                )
                result = curs.fetchone()
                remove_todays_entry_if_unchecked(curs, data['id'])
                conn.commit()
            except Exception:
                conn.rollback()
                return jsonify({"status": -1}), 500

    return jsonify({"status": 0, "habit": dict(result)}), 200

@app.route('/get-all-habits', methods=['POST'])
def get_all_habits():
    data = request.get_json()
    user_id = data['user_id']
    
    with get_conn_obj() as conn:
        with conn.cursor(cursor_factory=RealDictCursor) as curs:
            try:
                curs.execute("SELECT * FROM habits WHERE user_id = %s AND deleted_at IS NULL", (user_id,))
                habits = curs.fetchall()
                return jsonify({"status": 0, "habits": [dict(h) for h in habits]}), 200
            except Exception as e:
                return jsonify({"status": -1}), 500

@app.route('/get-checklist', methods=['POST'])
def get_checklist():
    data = request.get_json()
    user_id = data['user_id']
    today = date.today()
    today_weekday = today.isoweekday() % 7

    with get_conn_obj() as conn:
        with conn.cursor(cursor_factory=RealDictCursor) as curs:
            try:
                curs.execute("SELECT * FROM checklists WHERE user_id = %s AND date = %s", (user_id, today))
                checklist = curs.fetchone()

                if checklist is None:
                    curs.execute("INSERT INTO checklists (user_id, date) VALUES (%s, %s) RETURNING *", (user_id, today))
                    checklist = curs.fetchone()
                    curs.execute("SELECT * FROM habits WHERE user_id = %s AND deleted_at IS NULL AND %s = ANY(schedule)", (user_id, today_weekday))
                    habits = curs.fetchall()
                    for habit in habits:
                        curs.execute("INSERT INTO checklist_entries (checklist_id, habit_id) VALUES (%s, %s)", (checklist['id'], habit['id']))

                curs.execute("SELECT * FROM habits WHERE user_id = %s AND deleted_at IS NULL", (user_id,))
                habits = curs.fetchall()

                curs.execute("SELECT * FROM checklist_entries WHERE checklist_id = %s", (checklist['id'],))
                entries = curs.fetchall()

                conn.commit()
                return jsonify({"status": 0, "habits": [dict(h) for h in habits], "entries": [dict(e) for e in entries]}), 200
            except Exception as e:
                conn.rollback()
                return jsonify({"status": -1}), 500

@app.route('/get-growth-data', methods=['POST'])
def get_growth_data():
    data    = request.get_json()
    user_id = data['user_id']
    today   = date.today()

    with get_conn_obj() as conn:
        with conn.cursor(cursor_factory=RealDictCursor) as curs:
            try:
                # All-time total completed
                curs.execute("""
                    SELECT COALESCE(SUM(CASE WHEN ce.checked THEN 1 ELSE 0 END), 0) AS total
                    FROM checklist_entries ce
                    JOIN checklists c ON c.id = ce.checklist_id
                    WHERE c.user_id = %s
                """, (user_id,))
                total_completed = int(curs.fetchone()['total'])

                # All-time perfect days (all habits completed that day)
                curs.execute("""
                    SELECT COUNT(*) AS cnt
                    FROM (
                        SELECT c.date
                        FROM checklists c
                        JOIN checklist_entries ce ON ce.checklist_id = c.id
                        WHERE c.user_id = %s
                        GROUP BY c.date
                        HAVING COUNT(ce.id) > 0
                           AND SUM(CASE WHEN ce.checked THEN 1 ELSE 0 END) = COUNT(ce.id)
                    ) AS perfect
                """, (user_id,))
                perfect_days = int(curs.fetchone()['cnt'])

                # Dates with at least one completed habit (for streak)
                curs.execute("""
                    SELECT DISTINCT c.date
                    FROM checklists c
                    JOIN checklist_entries ce ON ce.checklist_id = c.id
                    WHERE c.user_id = %s AND ce.checked = true
                    ORDER BY c.date DESC
                """, (user_id,))
                active_dates = {row['date'] for row in curs.fetchall()}

                # Count consecutive days ending today (or yesterday if today has no data yet)
                streak  = 0
                current = today
                if current not in active_dates:
                    current = today - timedelta(days=1)
                while current in active_dates:
                    streak  += 1
                    current -= timedelta(days=1)

                return jsonify({
                    "status":          0,
                    "total_completed": total_completed,
                    "perfect_days":    perfect_days,
                    "streak_days":     streak
                }), 200
            except Exception:
                return jsonify({"status": -1}), 500

@app.route('/get-report', methods=['POST'])
def get_report():
    data = request.get_json()
    user_id = data['user_id']
    year    = data['year']
    month   = data['month']

    today      = date.today()
    week_start = today - timedelta(days=6)

    day_labels = {0: '일', 1: '월', 2: '화', 3: '수', 4: '목', 5: '금', 6: '토'}

    with get_conn_obj() as conn:
        with conn.cursor(cursor_factory=RealDictCursor) as curs:
            try:
                # ── Monthly summary ────────────────────────────────────────
                curs.execute("""
                    SELECT
                        COALESCE(COUNT(ce.id), 0)                                              AS total,
                        COALESCE(SUM(CASE WHEN ce.checked THEN 1 ELSE 0 END), 0) AS completed
                    FROM checklists c
                    LEFT JOIN checklist_entries ce ON ce.checklist_id = c.id
                    WHERE c.user_id = %s
                      AND EXTRACT(YEAR  FROM c.date) = %s
                      AND EXTRACT(MONTH FROM c.date) = %s
                """, (user_id, year, month))
                monthly       = curs.fetchone()
                m_total       = monthly['total']       or 0
                m_completed   = int(monthly['completed'] or 0)
                monthly_rate  = (m_completed * 100 // m_total) if m_total > 0 else 0

                # ── All-time total completed ───────────────────────────────
                curs.execute("""
                    SELECT COALESCE(SUM(CASE WHEN ce.checked THEN 1 ELSE 0 END), 0) AS total_completed
                    FROM checklist_entries ce
                    JOIN checklists c ON c.id = ce.checklist_id
                    WHERE c.user_id = %s
                """, (user_id,))
                total_completed = int((curs.fetchone() or {}).get('total_completed', 0))

                # ── Last 7 days ────────────────────────────────────────────
                curs.execute("""
                    SELECT
                        c.date,
                        COUNT(ce.id)                                              AS total,
                        COALESCE(SUM(CASE WHEN ce.checked THEN 1 ELSE 0 END), 0) AS completed
                    FROM checklists c
                    LEFT JOIN checklist_entries ce ON ce.checklist_id = c.id
                    WHERE c.user_id = %s AND c.date >= %s
                    GROUP BY c.date
                    ORDER BY c.date
                """, (user_id, week_start))
                db_week = {row['date']: row for row in curs.fetchall()}

                week_data = []
                for i in range(6, -1, -1):
                    d       = today - timedelta(days=i)
                    row     = db_week.get(d, {})
                    weekday = d.isoweekday() % 7
                    week_data.append({
                        "date":      str(d),
                        "label":     day_labels.get(weekday, ""),
                        "total":     row.get('total', 0),
                        "completed": int(row.get('completed', 0))
                    })

                # ── Weekly trend within month ──────────────────────────────
                curs.execute("""
                    SELECT
                        CEIL(EXTRACT(DAY FROM c.date) / 7.0)::int          AS week_num,
                        COUNT(ce.id)                                        AS total,
                        COALESCE(SUM(CASE WHEN ce.checked THEN 1 ELSE 0 END), 0) AS completed
                    FROM checklists c
                    LEFT JOIN checklist_entries ce ON ce.checklist_id = c.id
                    WHERE c.user_id = %s
                      AND EXTRACT(YEAR  FROM c.date) = %s
                      AND EXTRACT(MONTH FROM c.date) = %s
                    GROUP BY week_num
                    ORDER BY week_num
                """, (user_id, year, month))
                trend_data = []
                for row in curs.fetchall():
                    t    = row['total']
                    c    = int(row['completed'])
                    rate = (c * 100 // t) if t > 0 else 0
                    trend_data.append({"label": f"{row['week_num']}주차", "rate": rate})

                # ── Per-habit stats for the month ─────────────────────────
                curs.execute("""
                    SELECT
                        h.id   AS habit_id,
                        h.name,
                        COUNT(ce.id)                                              AS total,
                        COALESCE(SUM(CASE WHEN ce.checked THEN 1 ELSE 0 END), 0) AS completed
                    FROM habits h
                    JOIN checklist_entries ce ON ce.habit_id  = h.id
                    JOIN checklists        c  ON c.id         = ce.checklist_id
                    WHERE c.user_id = %s
                      AND EXTRACT(YEAR  FROM c.date) = %s
                      AND EXTRACT(MONTH FROM c.date) = %s
                    GROUP BY h.id, h.name
                    ORDER BY completed DESC
                """, (user_id, year, month))
                habit_stats = []
                for row in curs.fetchall():
                    t    = row['total']
                    c    = int(row['completed'])
                    rate = (c * 100 // t) if t > 0 else 0
                    habit_stats.append({
                        "habit_id":  row['habit_id'],
                        "name":      row['name'],
                        "total":     t,
                        "completed": c,
                        "rate":      rate
                    })

                return jsonify({
                    "status":          0,
                    "monthly_rate":    monthly_rate,
                    "total_completed": total_completed,
                    "week_data":       week_data,
                    "trend_data":      trend_data,
                    "habit_stats":     habit_stats
                }), 200
            except Exception:
                return jsonify({"status": -1}), 500

@app.route('/get-month-calendar', methods=['POST'])
def get_month_calendar():
    data = request.get_json()
    user_id = data['user_id']
    year = data['year']
    month = data['month']

    with get_conn_obj() as conn:
        with conn.cursor(cursor_factory=RealDictCursor) as curs:
            try:
                curs.execute("""
                    SELECT
                        c.date,
                        COUNT(ce.id)                                              AS total,
                        COALESCE(SUM(CASE WHEN ce.checked THEN 1 ELSE 0 END), 0) AS completed
                    FROM checklists c
                    LEFT JOIN checklist_entries ce ON ce.checklist_id = c.id
                    WHERE c.user_id = %s
                      AND EXTRACT(YEAR  FROM c.date) = %s
                      AND EXTRACT(MONTH FROM c.date) = %s
                    GROUP BY c.date
                    ORDER BY c.date
                """, (user_id, year, month))
                rows = curs.fetchall()
                return jsonify({
                    "status": 0,
                    "days": [
                        {
                            "date":      str(row['date']),
                            "total":     row['total'],
                            "completed": int(row['completed'])
                        }
                        for row in rows
                    ]
                }), 200
            except Exception:
                return jsonify({"status": -1}), 500

@app.route('/toggle-entry', methods=['POST'])
def toggle_entry():
    data = request.get_json()
    entry_id = data['entry_id']
    checked = data['checked']

    with get_conn_obj() as conn:
        with conn.cursor(cursor_factory=RealDictCursor) as curs:
            try:
                curs.execute("""
                    UPDATE checklist_entries
                    SET checked = %s, checked_at = %s
                    WHERE id = %s
                    RETURNING *
                """, (checked, datetime.now() if checked else None, entry_id))
                conn.commit()
                return jsonify({"status": 0}), 200
            except Exception:
                conn.rollback()
                return jsonify({"status": -1}), 500

@app.route('/query-llm', methods=['POST'])
def get_llm_response():
    data = request.get_json()
    user_id = data.get('user_id')
    message_text = data.get('message') or data.get('query', '')

    with get_conn_obj() as conn:
        with conn.cursor(cursor_factory=RealDictCursor) as curs:
            try:
                curs.execute("SELECT username FROM users WHERE id = %s", (user_id,))
                user_row = curs.fetchone()

                curs.execute(
                    "SELECT name, description FROM habits WHERE user_id = %s AND deleted_at IS NULL",
                    (user_id,)
                )
                habits = curs.fetchall()

                curs.execute(
                    "INSERT INTO chat_messages (user_id, role, content) VALUES (%s, 'user', %s)",
                    (user_id, message_text)
                )

                curs.execute(
                    "SELECT COUNT(*) AS cnt FROM chat_messages WHERE user_id = %s",
                    (user_id,)
                )
                total_messages = curs.fetchone()['cnt']

                curs.execute(
                    "SELECT summary FROM chat_summaries WHERE user_id = %s ORDER BY created_at DESC LIMIT 1",
                    (user_id,)
                )
                summary_row = curs.fetchone()
                summary_text = summary_row['summary'] if summary_row else None

                curs.execute(
                    """
                    SELECT role, content FROM chat_messages
                    WHERE user_id = %s
                    ORDER BY created_at DESC
                    LIMIT %s
                    """,
                    (user_id, _RAW_WINDOW)
                )
                history = list(reversed(curs.fetchall()))

                curs.execute(
                    """
                    SELECT h.name, ce.checked
                    FROM checklists c
                    JOIN checklist_entries ce ON ce.checklist_id = c.id
                    JOIN habits h ON h.id = ce.habit_id
                    WHERE c.user_id = %s AND c.date = CURRENT_DATE
                    ORDER BY h.name
                    """,
                    (user_id,)
                )
                today_entries = curs.fetchall()

                curs.execute(
                    """
                    SELECT h.name,
                           COUNT(ce.id) AS total,
                           COALESCE(SUM(CASE WHEN ce.checked THEN 1 ELSE 0 END), 0) AS completed
                    FROM habits h
                    JOIN checklist_entries ce ON ce.habit_id = h.id
                    JOIN checklists c ON c.id = ce.checklist_id
                    WHERE c.user_id = %s
                      AND h.deleted_at IS NULL
                      AND c.date >= CURRENT_DATE - INTERVAL '30 days'
                    GROUP BY h.name
                    ORDER BY h.name
                    """,
                    (user_id,)
                )
                habit_rates = curs.fetchall()

                conn.commit()
            except Exception:
                conn.rollback()
                return jsonify({"status": -1}), 500

    username = user_row['username'] if user_row else '사용자'
    if habits:
        habits_text = '\n'.join(f"- {h['name']}: {h['description'] or '설명 없음'}" for h in habits)
    else:
        habits_text = "현재 등록된 습관이 없습니다."

    if today_entries:
        today_text = '\n'.join(
            f"- {e['name']}: {'완료' if e['checked'] else '미완료'}"
            for e in today_entries
        )
    else:
        today_text = "오늘 예정된 습관이 없습니다."

    if habit_rates:
        rates_text = '\n'.join(
            f"- {r['name']}: {int(r['completed'])}/{int(r['total'])} ({int(r['completed']) * 100 // int(r['total'])}%)"
            for r in habit_rates if int(r['total']) > 0
        ) or "데이터 없음"
    else:
        rates_text = "데이터 없음"

    system_prompt = (
        f"당신은 DailyBloom의 AI 습관 코치입니다. 사용자의 습관 형성을 친절하게 도와주세요.\n\n"
        f"사용자 이름: {username}\n\n"
        f"현재 활성 습관:\n{habits_text}\n\n"
        f"오늘의 체크리스트:\n{today_text}\n\n"
        f"최근 30일 습관 달성률:\n{rates_text}\n\n"
    )
    if summary_text:
        system_prompt += f"이전 대화 요약:\n{summary_text}\n\n"
    system_prompt += "항상 한국어로 답변하고, 따뜻하고 격려하는 톤을 유지해주세요. 마크다운 기호(**, *, #, ` 등)는 절대 사용하지 말고 일반 텍스트로만 답변해주세요. 답변은 2~3문장으로 간결하게 유지해주세요."

    ollama_messages = [{'role': 'system', 'content': system_prompt}]
    ollama_messages += [{'role': row['role'], 'content': row['content']} for row in history]
    ollama_client = ollama.Client(f"http://{os.environ['OLLAMA_HOST']}:{os.environ['OLLAMA_DEFAULT_PORT']}")

    def generate():
        tokens = []
        try:
            for chunk in ollama_client.chat(model=_MODEL, messages=ollama_messages, stream=True):
                token = chunk['message']['content']
                if token:
                    tokens.append(token)
                    yield f"data: {json.dumps({'t': token})}\n\n"
        except Exception:
            logging.exception("LLM streaming failed")
            yield f"data: {json.dumps({'t': _FALLBACK})}\n\n"
            tokens.append(_FALLBACK)

        yield "data: [DONE]\n\n"

        full_reply = ''.join(tokens)
        try:
            with get_conn_obj() as conn:
                with conn.cursor() as curs:
                    curs.execute(
                        "INSERT INTO chat_messages (user_id, role, content) VALUES (%s, 'assistant', %s)",
                        (user_id, full_reply)
                    )
                    conn.commit()
        except Exception:
            logging.exception("Failed to save assistant message")

        if (total_messages + 1) % _SUMMARY_EVERY == 0:
            threading.Thread(
                target=_summarize_chat,
                args=(user_id, ollama_client),
                daemon=True
            ).start()

    resp = Response(stream_with_context(generate()), mimetype='text/event-stream')
    resp.headers['Cache-Control'] = 'no-cache'
    resp.headers['X-Accel-Buffering'] = 'no'
    return resp


def _summarize_chat(user_id, ollama_client):
    try:
        with get_conn_obj() as conn:
            with conn.cursor(cursor_factory=RealDictCursor) as curs:
                curs.execute(
                    "SELECT role, content FROM chat_messages WHERE user_id = %s ORDER BY created_at",
                    (user_id,)
                )
                all_msgs = curs.fetchall()

                curs.execute(
                    "SELECT summary FROM chat_summaries WHERE user_id = %s ORDER BY created_at DESC LIMIT 1",
                    (user_id,)
                )
                existing_row = curs.fetchone()
                existing_summary = existing_row['summary'] if existing_row else "없음"

        conversation_text = '\n'.join(
            f"{'사용자' if m['role'] == 'user' else 'AI'}: {m['content']}"
            for m in all_msgs
        )
        summary_prompt = (
            f"다음은 사용자와 AI 습관 코치의 대화입니다. 핵심 내용을 3~5문장으로 요약해 주세요. "
            f"사용자의 습관 목표, 진행 상황, 주요 결정사항을 포함해 주세요.\n\n"
            f"이전 요약: {existing_summary}\n\n"
            f"대화:\n{conversation_text}"
        )

        resp = ollama_client.chat(
            model=_MODEL,
            messages=[{'role': 'user', 'content': summary_prompt}]
        )
        new_summary = resp['message']['content'].strip()
        if not new_summary:
            return

        with get_conn_obj() as conn:
            with conn.cursor() as curs:
                curs.execute(
                    "INSERT INTO chat_summaries (user_id, summary) VALUES (%s, %s)",
                    (user_id, new_summary)
                )
                conn.commit()
    except Exception:
        pass


@app.route('/get-chat-messages', methods=['POST'])
def get_chat_messages():
    data = request.get_json()
    user_id = data['user_id']

    with get_conn_obj() as conn:
        with conn.cursor(cursor_factory=RealDictCursor) as curs:
            try:
                curs.execute(
                    "SELECT role, content, created_at FROM chat_messages WHERE user_id = %s ORDER BY created_at",
                    (user_id,)
                )
                rows = curs.fetchall()
                return jsonify({
                    "status": 0,
                    "messages": [
                        {
                            "role": row['role'],
                            "content": row['content'],
                            "created_at": row['created_at'].strftime('%Y-%m-%d %H:%M:%S')
                        }
                        for row in rows
                    ]
                }), 200
            except Exception:
                return jsonify({"status": -1}), 500


@app.route('/clear-chat', methods=['POST'])
def clear_chat():
    data = request.get_json()
    user_id = data['user_id']

    with get_conn_obj() as conn:
        with conn.cursor() as curs:
            try:
                curs.execute("DELETE FROM chat_messages WHERE user_id = %s", (user_id,))
                curs.execute("DELETE FROM chat_summaries WHERE user_id = %s", (user_id,))
                conn.commit()
                return jsonify({"status": 0}), 200
            except Exception:
                conn.rollback()
                return jsonify({"status": -1}), 500

if __name__ == '__main__':
    app.run(host='0.0.0.0', port=8080)