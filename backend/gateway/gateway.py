import os
import psycopg2
import ollama
from flask import Flask, request, jsonify
from psycopg2.extras import RealDictCursor
from datetime import date, datetime

def get_conn_obj():
    try:
        return psycopg2.connect(
            host=os.environ['POSTGRES_HOST'],
            dbname=os.environ['POSTGRES_DB'],
            user=os.environ['POSTGRES_USER'],
            password=os.environ['POSTGRES_PASSWORD']
        )
    except:
        return None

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

@app.route('/add-habit', methods=['POST'])
def add_habit():
    data = request.get_json()
    
    with get_conn_obj() as conn:
        with conn.cursor(cursor_factory=RealDictCursor) as curs:
            try:
                curs.execute("INSERT INTO habits (user_id, name, description, schedule) VALUES (%s, %s, %s, %s::int[])", (data['user_id'], data['name'], data['description'], data['schedule']))
                result = curs.fetchone()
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
                curs.execute("UPDATE habits SET deleted_at = %s WHERE id = %s RETURNING *", (datetime.now(), data['id']))
                result = curs.fetchone()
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
    try:
        message = {'role': 'user', 'content': data['query']}
        client = ollama.Client(f"http://{os.environ['OLLAMA_HOST']}:{os.environ['OLLAMA_DEFAULT_PORT']}")
        response = client.chat(model='gemma3:1b-it-qat', messages=[message])
        return jsonify({"status": 0, "message": response['message']['content']}), 200
    except Exception:
        return jsonify({"status": -1}), 500

if __name__ == '__main__':
    app.run(host='0.0.0.0', port=8080)