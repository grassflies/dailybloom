# DailyBloom Backend API

Base URL: `http://<host>:8080`

모든 입/출력은 JSON 형식입니다.

---

### GET `/`

기본 sanity check.

**Response `200`**
```json
{ "message": "Welcome to DailyBloom!" }
```

---

### POST `/add-user`

새로운 사용자를 생성합니다. 비밀번호는 해시되지 않은 상태로 관리합니다.

**Request body**
```json
{
  "email": "danwoong@example.com",
  "username": "단웅이",
  "password": "dan"
}
```

**Response `200`** - 사용자 생성에 성공한 경우이며, 생성된 사용자를 반환합니다.

```json
{
  "status": 0,
  "user": {
    "id": 1,
    "email": "danwoong@example.com",
    "username": "단웅이",
    "password": "dan",
    "created_at": "2026-05-12T07:19:28.199684",
    "is_first_login": true
  }
}
```

**Response `500`** - 사용자 생성에 실패한 경우입니다.
```json
{ "status": -1 }
```

---

### POST `/find-user`

이메일을 사용하여 사용자를 검색.

**Request body**
```json
{ "email": "danwoong@email.com" }
```

**Response `200`** - 사용자 검색에 성공한 경우이며, 사용자 정보를 반환합니다.
```json
{
  "status": 0,
  "user": {
    "id": 1,
    "email": "danwoong@example.com",
    "username": "단웅이",
    "password": "dan",
    "created_at": "1970-01-01T00:00:00.000000",
    "is_first_login": true
  }
}
```

**Response `500`** - 사용자 생성에 실패한 경우입니다.
```json
{ "status": -1 }
```

---

### POST `/add-habit`

새로운 습관을 추가합니다.

**Request body**
```json
{
  "user_id": 1,
  "name": "단비와 데이트",
  "description": "단비와 만나서 식사하고 오기",
  "schedule": [1, 2, 3, 4, 5, 6, 7]
}
```

**Response `200`** - 습관 생성에 성공한 경우이며, 생성된 습관을 반환합니다.
```json
{
  "status": 0,
  "habit": {
    "id": 1,
    "user_id": 1,
    "name": "단비와 데이트",
    "description": "단비와 만나서 식사하고 오기",
    "schedule": [1, 2, 3, 4, 5, 6, 7],
    "created_at": "1970-01-01T00:00:00.000000",
    "deleted_at": null
  }
}
```

**Response `500`** - 습관 생성에 실패한 경우입니다.
```json
{ "status": -1 }
```

---

### POST `/remove-habit`

습관을 삭제합니다. 데이터베이스에서 실제로 삭제되지 않으며, `deleted_at` 필드가 설정됩니다.

**Request body**
```json
{ "id": 1 }
```

**Response `200`** - 습관 삭제에 성공한 경우이며, 삭제된 습관을 반환합니다.
```json
{
  "status": 0,
  "habit": {
    "id": 1,
    "user_id": 1,
    "name": "단비와 데이트",
    "description": "단비와 만나서 식사하고 오기",
    "schedule": [1, 2, 3, 4, 5, 6, 7],
    "created_at": "1970-01-01T00:00:00.000000",
    "deleted_at": "1970-01-01T00:00:00.000000"
  }
}
```

**Response `500`** - 습관 삭제에 실패한 경우입니다.
```json
{ "status": -1 }
```

---

### POST `/get-all-habits`

사용자의 삭제되지 않은 모든 습관을 검색합니다.

**Request body**
```json
{ "user_id": 1 }
```

**Response `200`** - 습관 검색에 성공한 경우이며, 사용자의 모든 (삭제되지 않은) 습관을 반환합니다.
```json
{
  "status": 0,
  "habits": [
    {
      "id": 1,
      "user_id": 1,
      "name": "단비와 데이트",
      "description": "단비와 만나서 식사하고 오기",
      "schedule": [0, 1, 2, 3, 4, 5, 6],
      "created_at": "1970-01-01T00:00:00.000000",
      "deleted_at": null
    },
    {
      "id": 2,
      "user_id": 1,
      "name": "죽전역 다녀오기",
      "description": "",
      "schedule": [2, 4, 6],
      "created_at": "1970-01-01T00:00:00.000000",
      "deleted_at": null
    }
  ]
}
```

**Response `500`** - 습관 검색에 실패한 경우입니다.
```json
{ "status": -1 }
```

---

### POST `/get-checklist`

사용자의 체크리스트를 반환합니다. 오늘의 체크리스트가 존재하지 않는다면, 존재하는 습관들의 날짜들을 이용하여 자동으로 새로 생성합니다.

**Request body**
```json
{ "user_id": 1 }
```

**Response `200`** - 체크리스트 검색/생성에 성공한 경우이며, 사용자의 습관들과 체크리스트 항목들을 반환합니다.
```json
{
  "status": 0,
  "habits": [
    { "id": 1, "user_id": 1, "name": "단비와 데이트", "description": "...", ... },
    { "id": 2, "user_id": 1, "name": "죽전역 다녀오기", "description": "...", ... }
  ],
  "entries": [
    { "id": 1, "checklist_id": 1, "habit_id": 1, "checked": false, "checked_at": null },
    { "id": 2, "checklist_id": 1, "habit_id": 2, "checked": false, "checked_at": null }
  ]
}
```

**Response `500`** - 체크리스트 검색/생성에 실패한 경우입니다.
```json
{ "status": -1 }
```

---

### POST `/toggle-entry`

체크리스트의 항목에 체크를 하거나 취소할 때 자동으로 발생하는 이벤트입니다.

**Request body**
```json
{
  "entry_id": 1,
  "checked": true
}
```

**Response `200`** - 데이터베이스에서 해당 항목이 올바르게 갱신되었음을 의미합니다.
```json
{ "status": 0 }
```

**Response `500`** - 체크리스트 항목의 갱신에 실패했음을 의미합니다.
```json
{ "status": -1 }
```

---

### POST `/query-llm`

LLM 모델에 질의를 보내고 답장을 받습니다.

**Request body**
```json
{ "query": "오늘 뭘 하면 좋을까?" }
```

**Response `200`** - 성공적으로 답장을 받은 경우입니다.
```json
{ "status": 0, "message": "가벼운 산책은 어떤가요?" }
```

**Response `500`** - 모델 질의에 실패했음을 의미합니다.
```json
{ "status": -1 }
```