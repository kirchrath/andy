"""OpenAI-compatible chat endpoint with fixed answers for the end-to-end tests.

Andy asks once per element type; the prompt tells which one. Every input becomes one task, so the tests can rely on a
predictable result; a marker like [e2e-note-123], [e2e-appointment-123], [e2e-shopping-123], [e2e-contract-123] or
[e2e-invoice-123] makes it that element instead ([e2e-appointment-soon-123]: the appointment begins in 3 minutes). The
project prompt answers with no project; a marker like [e2e-propose-123] makes the stub propose a new project. The marker
is copied into the title, so that a test finds its own element among those of other tests. Every element gets the tag
e2e-ki (tasks a second one, sent in capitals to see them normalized). The requested model is added to the title as well.

Questions to Andy ("You are Andy, the assistant"): the stub asks for a search with the marker of the question as its words,
then answers with what the search found; both are streamed like the provider does.
"""
import json
import re
from datetime import datetime, timedelta, timezone
from http.server import BaseHTTPRequestHandler, HTTPServer

PROMPTS = {
    "appointment": "You extract all appointments",
    "note": "keeping as a note for later reference",
    "shopping": "You find instructions for the shopping list",
    "contract": "You find contracts",
    "invoice": "You find invoices",
    "task": "You extract all tasks",
}
PROJECT_PROMPT = "whether the following input belongs to a"
TEST_MARKER = re.compile(r"\[e2e-[\w-]+\]")
ASK_PROMPT = "You are Andy, the assistant"


def title(prefix, body):
    model = json.loads(body).get("model", "unknown")
    marker = TEST_MARKER.search(body)
    return f"{prefix} ({model})" if marker is None else f"{prefix} ({model}) {marker.group(0)}"


def project_decision(body):
    # The input is the end of the prompt; the names of existing projects before it may contain markers as well.
    markers = TEST_MARKER.findall(body)
    if markers and markers[-1].startswith("[e2e-propose-"):
        return {"proposal": {"name": f"E2E project {markers[-1]}", "description": "Proposed by the AI stub"}}
    return {}


def wanted(kind, body):
    """Whether the input asks for this element type: without any marker it is a task."""
    marked = [k for k in ("note", "appointment", "shopping", "contract", "invoice") if f"[e2e-{k}-" in body]
    return kind in marked or (kind == "task" and not marked)


def qualification(kind, body):
    if not wanted(kind, body):
        return []
    if kind == "appointment":
        if "[e2e-appointment-soon-" in body:
            # The notification test needs an appointment that begins within the reminder time.
            start = (datetime.now(timezone.utc) + timedelta(minutes=3)).replace(second=0, microsecond=0)
        else:
            start = (datetime.now(timezone.utc) + timedelta(days=1)).replace(hour=10, minute=0, second=0, microsecond=0)
        return [{"title": title("E2E appointment", body), "start": start.isoformat(),
                           "end": (start + timedelta(hours=1)).isoformat(), "allDay": False,
                 "location": "Practice at the market", "tags": ["e2e-ki"]}]
    if kind == "note":
        return [{"title": title("E2E note", body), "summary": "Roof will be renovated in May", "tags": ["e2e-ki"]}]
    if kind == "shopping":
        return [{"text": title("E2E item", body), "quantity": 2, "action": "ADD"}]
    if kind == "contract":
        return [{"title": title("E2E contract", body), "provider": "E2E Telecom", "startDate": "2026-01-01",
                 "durationMonths": 24, "noticeAmount": 3, "noticeUnit": "MONTHS", "costAmount": 29.99,
                 "costCurrency": "EUR", "costInterval": "MONTHLY"}]
    if kind == "invoice":
        return [{"sender": title("E2E Sender", body), "amount": 59.9,
                 "currency": "EUR", "dueDate": "2099-01-31"}]
    return [{"title": title("E2E task", body), "priority": "NORMAL", "tags": ["E2E-KI", "errands"]}]


def chunk(delta, finish=None):
    return {"id": "e2e", "object": "chat.completion.chunk", "created": 0, "model": "stub",
            "choices": [{"index": 0, "delta": delta, "finish_reason": finish}]}


def ask_chunks(request):
    """The answer to a question: first the search for the marker of the question, then the text of its result."""
    messages = request["messages"]
    if messages[-1]["role"] == "tool":
        parts = ["E2E answer: ", str(messages[-1]["content"])[:300]]
        return [chunk({"role": "assistant", "content": part}) for part in parts] + [chunk({}, "stop")]
    question = next(m["content"] for m in reversed(messages) if m["role"] == "user")
    marker = TEST_MARKER.search(str(question))
    call = {"index": 0, "id": "call_e2e", "type": "function",
            "function": {"name": "search", "arguments": json.dumps({"text": marker.group(0) if marker else ""})}}
    return [chunk({"role": "assistant", "tool_calls": [call]}), chunk({}, "tool_calls")]


class Handler(BaseHTTPRequestHandler):
    def do_POST(self):
        body = self.rfile.read(int(self.headers.get("Content-Length", 0))).decode()
        if ASK_PROMPT in body:
            self.send_response(200)
            self.send_header("Content-Type", "text/event-stream")
            self.end_headers()
            for part in ask_chunks(json.loads(body)):
                self.wfile.write(f"data: {json.dumps(part)}\n\n".encode())
            self.wfile.write(b"data: [DONE]\n\n")
            return
        if PROJECT_PROMPT in body:
            answer = project_decision(body)
        else:
            kind = next((k for k, phrase in PROMPTS.items() if phrase in body), "task")
            answer = qualification(kind, body)
        payload = json.dumps({
            "id": "e2e",
            "object": "chat.completion",
            "created": 0,
            "model": "stub",
            "choices": [{"index": 0, "finish_reason": "stop",
                         "message": {"role": "assistant", "content": json.dumps(answer)}}],
            "usage": {"prompt_tokens": 1, "completion_tokens": 1, "total_tokens": 2},
        }).encode()
        self.send_response(200)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(payload)))
        self.end_headers()
        self.wfile.write(payload)


HTTPServer(("0.0.0.0", 8000), Handler).serve_forever()
