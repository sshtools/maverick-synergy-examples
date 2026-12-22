"""Test the real sshteam-lib client against a mock signing endpoint on loopback."""
import asyncio
from http.server import BaseHTTPRequestHandler, HTTPServer
import json
import os
from pathlib import Path
import tempfile
import threading
import time

import asyncssh


async def check(root, ca, host, port, user, expected, scenarios):
    pin = "127.0.0.1" if port == 22 else f"[127.0.0.1]:{port}"
    requests = []

    class Sign(BaseHTTPRequestHandler):
        def log_message(self, *args):
            pass

        def do_POST(self):
            assert self.path == "/api/v1/ssh/sign"
            assert self.headers["Authorization"] == "DPoP fixture" and self.headers["DPoP"]
            data = json.loads(self.rfile.read(int(self.headers["Content-Length"])))
            assert data["principal"] == user
            assert data["server_fingerprint"] == pinned.get_fingerprint(), data["server_fingerprint"]
            key = asyncssh.import_public_key(data["public_key"])
            requests.append(key.get_fingerprint())
            now = int(time.time())
            cert = ca.generate_user_certificate(
                key, "local-example", principals=[user if case != "principal" else "mismatch"],
                valid_after=now - 60, valid_before=now - 10 if case == "expired" else now + 60,
                permit_agent_forwarding=False, permit_port_forwarding=False,
                permit_x11_forwarding=False, permit_pty=False, permit_user_rc=False)
            body = json.dumps({"certificate": cert.export_certificate().decode().strip()}).encode()
            self.send_response(200)
            self.send_header("Content-Type", "application/json")
            self.send_header("Content-Length", str(len(body)))
            self.end_headers()
            self.wfile.write(body)

    target = Path(__file__).resolve().parent / "target"
    cp = str(target / "test-classes") + os.pathsep + str(target / "classes") + os.pathsep + (target / "cp").read_text().strip()
    with HTTPServer(("127.0.0.1", 0), Sign) as api:
        threading.Thread(target=api.serve_forever, daemon=True).start()
        try:
            failures = []
            for name in ("synergy", "jsch", "mina", "sshj"):
                for case in scenarios:
                    pinned = asyncssh.generate_private_key("ecdsa-sha2-nistp256") if case == "host" else host
                    (root / "known_hosts").write_bytes(pin.encode() + b" " + pinned.export_public_key())
                    before = len(requests)
                    proc = await asyncio.create_subprocess_exec(
                        "java", "-cp", cp, "LocalCheck", str(api.server_port), str(root),
                        user, str(port), name, stdout=-1, stderr=-1)
                    try:
                        out, err = await asyncio.wait_for(proc.communicate(), 20)
                    except asyncio.TimeoutError:
                        proc.kill()
                        await proc.wait()
                        raise
                    ok = (proc.returncode == 0 and out.strip() == expected if case == "valid"
                          else proc.returncode != 0 and not out.strip())
                    if not ok or len(requests) != before + 1:
                        print(name, case, "FAILED", err.decode()[:1100], flush=True)
                        failures.append((name, case))
                    else:
                        print(name, case, "PASS", flush=True)
            assert not failures and len(requests) == len(set(requests)), failures
        finally:
            api.shutdown()


async def main():
    ca = asyncssh.generate_private_key("ecdsa-sha2-nistp256")
    host = asyncssh.generate_private_key("ecdsa-sha2-nistp256")

    class Server(asyncssh.SSHServer):
        def public_key_auth_supported(self):
            return True

        def validate_ca_key(self, username, key):
            return username == "demo" and key == ca.convert_to_public()

    async def command(process):
        if process.command == "hostname":
            process.stdout.write("local-example\n")
            process.exit(0)
        else:
            process.exit(1)

    with tempfile.TemporaryDirectory() as folder:
        async with await asyncssh.create_server(
                Server, "127.0.0.1", 0, server_host_keys=[host], process_factory=command) as server:
            await check(Path(folder), ca, host, server.get_port(), "demo", b"local-example",
                        ["valid", "expired", "principal", "host"])


if __name__ == "__main__":
    asyncio.run(main())
