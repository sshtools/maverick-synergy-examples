"""Run from the repository root after Maven compilation."""
import asyncio
import os
from pathlib import Path
import secrets
import tempfile
import asyncssh


async def test():
    password = secrets.token_hex(24)
    key = asyncssh.generate_private_key("ecdsa-sha2-nistp256")
    other = asyncssh.generate_private_key("ecdsa-sha2-nistp256")
    attempts = []

    class Server(asyncssh.SSHServer):
        def begin_auth(self, username):
            attempts.append(username)
            return True

        def password_auth_supported(self):
            return True

        def validate_password(self, username, supplied):
            return username == "demo" and supplied == password

    async def command(process):
        if process.command == "hostname":
            process.stdout.write("test-host\n")
            process.exit(0)
        else:
            process.exit(1)

    with tempfile.TemporaryDirectory() as directory:
        root = Path(directory)
        home = root / "home"
        home.mkdir()
        source = root / "input.bin"
        source.write_bytes(secrets.token_bytes(65537))
        hosts = root / "known_hosts"
        async with await asyncssh.create_server(
            Server, "127.0.0.1", 0, server_host_keys=[key],
            process_factory=command,
            sftp_factory=lambda channel: asyncssh.SFTPServer(channel, chroot=bytes(home)),
        ) as server:
            port = str(server.get_port())
            for module in ("synergy", "jsch", "mina"):
                target = Path(module) / "target"
                cp = str(target / "classes") + os.pathsep + (target / "cp").read_text().strip()
                for scenario in ("trusted", "changed", "unknown", "bad-password"):
                    attempts.clear()
                    pinned = key if scenario != "changed" else other
                    prefix = f"[127.0.0.1]:{port} "
                    hosts.write_bytes(b"" if scenario == "unknown" else
                                      prefix.encode() + pinned.export_public_key())
                    dest = home / "result.bin"
                    dest.unlink(missing_ok=True)
                    env = dict(os.environ, SSH_PASSWORD="wrong" if scenario == "bad-password" else password)
                    proc = await asyncio.create_subprocess_exec(
                        "java", "-cp", cp, module.capitalize() + "Example",
                        "127.0.0.1", port, "demo", str(hosts), str(source), dest.name,
                        env=env, stdout=-1, stderr=-1)
                    try:
                        out, err = await asyncio.wait_for(proc.communicate(), 18)
                    except asyncio.TimeoutError:
                        proc.kill()
                        await proc.wait()
                        raise
                    if scenario == "trusted":
                        assert proc.returncode == 0, err.decode()[:1500]
                        assert out.strip() == b"test-host", out
                        assert dest.read_bytes() == source.read_bytes()
                    else:
                        assert proc.returncode != 0 and not dest.exists() and not out, scenario
                        assert bool(attempts) == (scenario == "bad-password"), scenario
                    print(module, scenario, "PASS", flush=True)


asyncio.run(test())
