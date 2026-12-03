"""Isolated Alertmanager receiver. Records delivery without contacting external systems."""

import json
from http.server import BaseHTTPRequestHandler, HTTPServer


class Receiver(BaseHTTPRequestHandler):
    def do_POST(self):
        if self.path != "/alerts":
            self.send_error(404)
            return
        size = int(self.headers.get("Content-Length", "0"))
        if not 0 < size <= 65536:
            self.send_error(413)
            return
        envelope = json.loads(self.rfile.read(size))
        for alert in envelope.get("alerts", []):
            print(json.dumps({
                "alertname": alert["labels"].get("alertname"),
                "status": alert["status"],
                "receivedBy": "local-evidence",
                "source": alert["labels"].get("source", "prometheus"),
            }), flush=True)
        self.send_response(204)
        self.end_headers()


HTTPServer(("", 8090), Receiver).serve_forever()
