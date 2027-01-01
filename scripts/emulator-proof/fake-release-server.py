#!/usr/bin/env python3
import argparse
import json
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

parser = argparse.ArgumentParser()
parser.add_argument("--apk", required=True, type=Path)
parser.add_argument("--port", type=int, default=8080)
args = parser.parse_args()
apk = args.apk.resolve()
if not apk.is_file():
    raise SystemExit(f"APK does not exist: {apk}")

class Handler(BaseHTTPRequestHandler):
    def do_GET(self):
        if self.path.startswith("/repos/HiromiShikata/meeting-voice-input-android/releases"):
            body = json.dumps([
                {"tag_name": "v24", "body": "fix(setup): guide one next step on the main screen", "assets": [{"name": "meeting-voice-input-24.apk", "url": "http://10.0.2.2:8080/download/meeting-voice-input-24.apk"}]},
                {"tag_name": "v23", "body": "Released v23", "assets": [{"name": "meeting-voice-input-23.apk", "url": "http://10.0.2.2:8080/download/meeting-voice-input-23.apk"}]},
            ]).encode()
            self.send_response(200)
            self.send_header("Content-Type", "application/json")
            self.send_header("Content-Length", str(len(body)))
            self.end_headers()
            self.wfile.write(body)
            return
        if self.path == "/download/meeting-voice-input-24.apk":
            data = apk.read_bytes()
            self.send_response(200)
            self.send_header("Content-Type", "application/vnd.android.package-archive")
            self.send_header("Content-Length", str(len(data)))
            self.end_headers()
            self.wfile.write(data)
            return
        self.send_error(404)

    def log_message(self, fmt, *values):
        print(f"{time.monotonic():.1f} {fmt % values}", flush=True)

ThreadingHTTPServer(("0.0.0.0", args.port), Handler).serve_forever()
