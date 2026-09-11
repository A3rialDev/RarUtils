#!/usr/bin/env python3
"""
Local speech-to-text server for RarUtils voice moderation.

Inspired by VoiceSentinel (https://github.com/jackh54/VoiceSentinel) which uses
faster-whisper for free on-server transcription.

Install:
  pip install faster-whisper

Run:
  python voice-stt-server.py

Then set in plugins/RarUtils/utils/gameplay/voice-moderation.yml:
  provider: external
  external.url: 'http://127.0.0.1:8765/analyze'

The plugin sends WAV audio; this returns a transcript. RarUtils runs the same
blocked-word / insult-strike logic as chat filter on the transcript.
"""

from __future__ import annotations

import base64
import json
import os
import tempfile
import threading
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

try:
    from faster_whisper import WhisperModel
except ImportError as exc:
    raise SystemExit(
        "Missing faster-whisper. Install with: pip install faster-whisper"
    ) from exc

HOST = os.environ.get("RARUTILS_VOICE_HOST", "127.0.0.1")
PORT = int(os.environ.get("RARUTILS_VOICE_PORT", "8765"))
MODEL = os.environ.get("RARUTILS_WHISPER_MODEL", "Systran/faster-whisper-small.en")
DEVICE = os.environ.get("RARUTILS_WHISPER_DEVICE", "cpu")
COMPUTE = os.environ.get("RARUTILS_WHISPER_COMPUTE", "int8")

_model_lock = threading.Lock()
_model: WhisperModel | None = None


def get_model() -> WhisperModel:
    global _model
    with _model_lock:
        if _model is None:
            print(f"Loading whisper model {MODEL} ({DEVICE}/{COMPUTE})...")
            _model = WhisperModel(MODEL, device=DEVICE, compute_type=COMPUTE)
            print("Model ready.")
        return _model


def transcribe_wav(path: str) -> str:
    model = get_model()
    segments, _info = model.transcribe(path, beam_size=1, vad_filter=True)
    parts = [segment.text.strip() for segment in segments if segment.text.strip()]
    return " ".join(parts).strip()


class Handler(BaseHTTPRequestHandler):
    def log_message(self, fmt: str, *args) -> None:
        print(f"[voice-stt] {self.address_string()} - {fmt % args}")

    def do_POST(self) -> None:
        if self.path.rstrip("/") not in ("/analyze", "/"):
            self.send_error(404)
            return
        length = int(self.headers.get("Content-Length", "0"))
        raw = self.rfile.read(length)
        try:
            payload = json.loads(raw.decode("utf-8"))
            audio_b64 = payload.get("audioBase64", "")
            if not audio_b64:
                raise ValueError("audioBase64 missing")
            wav = base64.b64decode(audio_b64)
            with tempfile.NamedTemporaryFile(suffix=".wav", delete=False) as tmp:
                tmp.write(wav)
                tmp_path = tmp.name
            try:
                transcript = transcribe_wav(tmp_path)
            finally:
                os.unlink(tmp_path)
            response = {
                "allowed": True,
                "transcript": transcript,
                "reason": "",
                "severity": "low",
            }
            body = json.dumps(response).encode("utf-8")
            self.send_response(200)
            self.send_header("Content-Type", "application/json")
            self.send_header("Content-Length", str(len(body)))
            self.end_headers()
            self.wfile.write(body)
        except Exception as exc:
            print(f"Error: {exc}")
            err = json.dumps({"allowed": True, "transcript": "", "reason": str(exc)}).encode("utf-8")
            self.send_response(500)
            self.send_header("Content-Type", "application/json")
            self.send_header("Content-Length", str(len(err)))
            self.end_headers()
            self.wfile.write(err)

    def do_GET(self) -> None:
        if self.path.rstrip("/") == "/health":
            body = b'{"ok":true}'
            self.send_response(200)
            self.send_header("Content-Type", "application/json")
            self.send_header("Content-Length", str(len(body)))
            self.end_headers()
            self.wfile.write(body)
            return
        self.send_error(404)


def main() -> None:
    server = ThreadingHTTPServer((HOST, PORT), Handler)
    print(f"RarUtils voice STT server on http://{HOST}:{PORT}/analyze")
    print("Set voice-moderation.yml provider=external and external.url to this URL.")
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        print("\nStopped.")


if __name__ == "__main__":
    main()
