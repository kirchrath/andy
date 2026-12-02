"""OpenAI-compatible chat endpoint with fixed answers for the end-to-end tests.

The classification prompt asks for element types, the qualification prompts for items. Every input becomes one
task, so the tests can rely on a predictable result; a marker like [e2e-alert-123], [e2e-note-123] or
[e2e-appointment-123] or [e2e-shopping-123] makes it an alert, a note, an appointment or two items to buy (tomorrow 10:00-11:00 UTC) instead; [e2e-appointment-soon-123] makes the appointment begin in 3 minutes. The project prompt answers
with no project; a marker like [e2e-propose-123] makes the stub propose a new project. The marker is copied into the title, so that a test finds its own element among those of
other tests. Every element gets the tag e2e-ki (tasks and alerts a second one; the task tags are sent in capitals to see them normalized). The requested model is added to the title as well, so that a test sees which provider analyzed an input.
"""
import json
import re
import uuid
from datetime import datetime, timedelta, timezone
from http.server import BaseHTTPRequestHandler, HTTPServer

CLASSIFICATION_MARKER = "Element types"
ALERT_PROMPT = "You extract all alerts"
NOTE_PROMPT = "You summarize"
APPOINTMENT_PROMPT = "You extract all appointments"
SHOPPING_PROMPT = "You extract all items to buy"
PROJECT_PROMPT = "Decide whether the following input belongs to a project"
ASK_PROMPT = "You are Andy, the assistant of one person"
TEST_MARKER = re.compile(r"\[e2e-[\w-]+\]")


def classification(body):
    if "[e2e-alert-" in body:
        return {"types": ["ALERT"]}
    if "[e2e-note-" in body:
        return {"types": ["NOTE"]}
    if "[e2e-appointment-" in body:
        return {"types": ["APPOINTMENT"]}
    if "[e2e-shopping-" in body:
        return {"types": ["SHOPPING_ITEM"]}
    return {"types": ["TASK"]}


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


def qualification(body):
    if ALERT_PROMPT in body:
        return {"items": [{"title": title("E2E alert", body), "message": "Disk almost full",
                           "severity": "CRITICAL", "affectedSystem": "nas01", "tags": ["e2e-ki", "disk"]}]}
    if APPOINTMENT_PROMPT in body:
        if "[e2e-appointment-soon-" in body:
            # The notification test needs an appointment that begins within the reminder time.
            start = (datetime.now(timezone.utc) + timedelta(minutes=3)).replace(second=0, microsecond=0)
        else:
            start = (datetime.now(timezone.utc) + timedelta(days=1)).replace(hour=10, minute=0, second=0, microsecond=0)
        return {"items": [{"title": title("E2E appointment", body), "start": start.isoformat(),
                           "end": (start + timedelta(hours=1)).isoformat(), "allDay": False,
                           "location": "Practice at the market", "tags": ["e2e-ki"]}]}
    if SHOPPING_PROMPT in body:
        # Two articles per input: one with quantity, unit and category, one without; the marker makes the names unique.
        return {"items": [{"name": title("E2E milk", body), "quantity": 2, "unit": "l", "category": "E2E dairy",
                           "note": "organic"},
                          {"name": title("E2E bread", body)}]}
    if NOTE_PROMPT in body:
        return {"items": [{"title": title("E2E note", body), "summary": "Roof will be renovated in May", "tags": ["e2e-ki"]}]}
    return {"items": [{"title": title("E2E task", body), "priority": "NORMAL", "tags": ["E2E-KI", "errands"]}]}


def chunk(delta, finish=None):
    return "data: " + json.dumps({
        "id": "e2e-ask", "object": "chat.completion.chunk", "created": 0, "model": "stub",
        "choices": [{"index": 0, "delta": delta, "finish_reason": finish}],
    }) + "\n\n"


def ask_answer(body):
    """A question to Andy: the first answer asks for a tool, the second one (after the tool answered) writes the text.

    A marker [e2e-ask-...] in the question is searched for with searchElements; [e2e-ask-propose-...] makes the stub
    propose to create something instead. Streams server-sent events like the real providers do.
    """
    request = json.loads(body)
    messages = request["messages"]
    question = next(m["content"] for m in reversed(messages) if m["role"] == "user")
    marker = TEST_MARKER.search(question)
    results = [m["content"] for m in messages if m["role"] == "tool"]
    if not results:
        if "[e2e-ask-propose-" in question:
            name, arguments = "proposeCreate", {"text": f"Call the tax adviser {marker.group(0)}"}
        else:
            name, arguments = "searchElements", {"text": marker.group(0)} if marker else {}
        call = {"index": 0, "id": f"call_{uuid.uuid4().hex[:8]}", "type": "function",
                "function": {"name": name, "arguments": json.dumps(arguments)}}
        return chunk({"role": "assistant", "tool_calls": [call]}) + chunk({}, "tool_calls") + "data: [DONE]\n\n"
    found = re.search(r'"id"\s*:\s*"([0-9a-f-]{36})"', results[-1])
    text = f"One hit [src:{found.group(1)}]." if found else "Proposed."
    pieces = [text[:8], text[8:]]
    return (chunk({"role": "assistant", "content": ""}) + "".join(chunk({"content": p}) for p in pieces)
            + chunk({}, "stop") + "data: [DONE]\n\n")


class Handler(BaseHTTPRequestHandler):
    def do_POST(self):
        body = self.rfile.read(int(self.headers.get("Content-Length", 0))).decode()
        if ASK_PROMPT in body:
            payload = ask_answer(body).encode()
            self.send_response(200)
            self.send_header("Content-Type", "text/event-stream")
            self.send_header("Content-Length", str(len(payload)))
            self.end_headers()
            self.wfile.write(payload)
            return
        if PROJECT_PROMPT in body:
            answer = project_decision(body)
        else:
            answer = classification(body) if CLASSIFICATION_MARKER in body else qualification(body)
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
