"""Stand-in for the servers behind the targets and OAuth connections, for the end-to-end tests (not for production).

- OAuth (Google): /authorize sends the browser straight back with a code, /token swaps it for a refresh token and the
  refresh token for an access token. POST /control/revoke makes every refresh token issued so far invalid (the provider
  "refuses the sign-in", as Google does when the member withdraws the access).
- CalDAV: /caldav/ takes PROPFIND and PUT/DELETE of <uid>.ics for the user me with the password secret.
- Google Tasks: /google/tasks/v1/... (lists and tasks of the account) for the access token stub-access.
- GET /state shows what the targets received, so that the tests can check it.

Traefik routes /oauth-stub/... to this server (without the prefix), so that the browser reaches /authorize and the tests
reach /state and /control/revoke; Andy itself talks to the server directly (http://provider-stub:8080).
"""
import base64
import json
import re
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import parse_qs, urlparse

CALDAV = {}
LISTS = {}
TASKS = {}
STATE = {"issued": 0, "revoked_up_to": 0, "counter": 0, "refuse": False}
BASIC = "Basic " + base64.b64encode(b"me:secret").decode()
CALDAV_ENTRY = re.compile(r"^/caldav/([^/]+)\.ics$")
GOOGLE_LISTS = "/google/tasks/v1/users/@me/lists"
GOOGLE_TASKS = re.compile(r"^/google/tasks/v1/lists/([^/]+)/tasks(?:/([^/]+))?$")


class Handler(BaseHTTPRequestHandler):
    def log_message(self, *args):
        pass

    def send(self, status, body=None, content_type="application/json", headers=None):
        data = b"" if body is None else (body if isinstance(body, bytes) else json.dumps(body).encode())
        self.send_response(status)
        self.send_header("Content-Type", content_type)
        self.send_header("Content-Length", str(len(data)))
        for name, value in (headers or {}).items():
            self.send_header(name, value)
        self.end_headers()
        self.wfile.write(data)

    def read(self):
        length = int(self.headers.get("Content-Length") or 0)
        return self.rfile.read(length).decode() if length else ""

    def json_body(self):
        text = self.read()
        return json.loads(text) if text else {}

    def next_id(self, prefix):
        STATE["counter"] += 1
        return f"{prefix}-{STATE['counter']}"

    def do_GET(self):
        url = urlparse(self.path)
        if url.path == "/authorize":
            query = parse_qs(url.query)
            target = f"{query['redirect_uri'][0]}?code=stub-code&state={query['state'][0]}"
            self.send(302, None, headers={"Location": target})
        elif url.path == "/state":
            self.send(200, {"caldav": CALDAV, "lists": LISTS, "tasks": TASKS})
        elif url.path.startswith("/google/"):
            self.google("GET", url)
        else:
            self.send(404)

    def do_POST(self):
        url = urlparse(self.path)
        if url.path == "/token":
            self.token(parse_qs(self.read()))
        elif url.path == "/control/revoke":
            STATE["revoked_up_to"] = STATE["issued"]
            self.send(204)
        elif url.path in ("/control/refuse", "/control/accept"):
            STATE["refuse"] = url.path == "/control/refuse"
            self.send(204)
        elif url.path.startswith("/google/"):
            self.google("POST", url)
        else:
            self.send(404)

    def do_PATCH(self):
        self.google("PATCH", urlparse(self.path))

    def do_PUT(self):
        self.caldav("PUT")

    def do_DELETE(self):
        url = urlparse(self.path)
        if url.path.startswith("/google/"):
            self.google("DELETE", url)
        else:
            self.caldav("DELETE")

    def do_PROPFIND(self):
        self.read()
        if self.headers.get("Authorization") != BASIC:
            self.send(401)
        else:
            self.send(207, b"<d:multistatus xmlns:d=\"DAV:\"/>", "application/xml")

    def token(self, form):
        grant = form.get("grant_type", [""])[0]
        if grant == "authorization_code":
            STATE["issued"] += 1
            self.send(200, {"refresh_token": f"stub-refresh-{STATE['issued']}", "access_token": "stub-access"})
        elif grant == "refresh_token":
            number = int(form.get("refresh_token", ["stub-refresh-0"])[0].rsplit("-", 1)[1])
            if STATE["refuse"] or number <= STATE["revoked_up_to"]:
                self.send(400, {"error": "invalid_grant"})
            else:
                self.send(200, {"access_token": "stub-access"})
        else:
            self.send(400, {"error": "unsupported_grant_type"})

    def caldav(self, method):
        body = self.read()
        if self.headers.get("Authorization") != BASIC:
            self.send(401)
            return
        match = CALDAV_ENTRY.match(urlparse(self.path).path)
        if match is None:
            self.send(404)
            return
        uid = match.group(1)
        if method == "DELETE":
            self.send(204 if CALDAV.pop(uid, None) is not None else 404)
        elif self.headers.get("If-Match") == "*" and uid not in CALDAV:
            self.send(412)
        else:
            created = uid not in CALDAV
            CALDAV[uid] = body
            self.send(201 if created else 204)

    def google(self, method, url):
        body = self.json_body() if method in ("POST", "PATCH") else {}
        if self.headers.get("Authorization") != "Bearer stub-access":
            self.send(401)
            return
        path = url.path
        if path == GOOGLE_LISTS and method == "GET":
            self.send(200, {"items": [{"id": key, "title": title} for key, title in LISTS.items()]})
        elif path == GOOGLE_LISTS and method == "POST":
            key = self.next_id("list")
            LISTS[key] = body["title"]
            self.send(200, {"id": key, "title": body["title"]})
        elif path == "/google/tasks/v1/lists/@default":
            self.send(200, {})
        else:
            self.task(method, path, body)

    def task(self, method, path, body):
        match = GOOGLE_TASKS.match(path)
        if match is None or (match.group(1) != "@default" and match.group(1) not in LISTS):
            self.send(404)
            return
        list_id, task_id = match.groups()
        if method == "POST" and task_id is None:
            key = self.next_id("task")
            TASKS[key] = {**body, "id": key, "list": list_id}
            self.send(200, TASKS[key])
        elif task_id in TASKS and method == "PATCH":
            TASKS[task_id].update(body)
            self.send(200, TASKS[task_id])
        elif task_id in TASKS and method == "DELETE":
            del TASKS[task_id]
            self.send(204)
        else:
            self.send(404)


ThreadingHTTPServer(("0.0.0.0", 8080), Handler).serve_forever()
