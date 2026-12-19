import os
from pathlib import Path
import socket
import subprocess
import time
# SCRIPT PROVIDED FOR:

# THIS SCRIPT MUST BE SAVED IN THE PARENT FOLDER THAT CONTAINS THE THREE
# PROJECT DIRECTORIES: Foodie-app, DS-Lab-NOC, and Courier-Service.
#
# It starts the complete local development environment in this order:
# 1. Starts the PostgreSQL database using Docker Compose from the Foodie folder.
# 2. Waits until PostgreSQL accepts connections on port 5432.
# 3. Starts the Foodie application on port 8080, the NOC service on port 8081,
#    and the Courier service on port 8082 by running each project's Maven
#    wrapper with Spring Boot.
# 4. Keeps the services running until the user presses Ctrl+C. It then asks
#    each application process to stop and waits for them to exit.
#
# The script does not start or stop PostgreSQL when it exits; the database
# container continues running until it is stopped separately with Docker Compose.


def wait_for_port(host: str, port: int, timeout: int = 30) -> None:
    deadline = time.time() + timeout
    while time.time() < deadline:
        try:
            with socket.create_connection((host, port), timeout=1):
                return
        except OSError:
            time.sleep(0.5)
    raise RuntimeError(f"Port {host}:{port} did not open within {timeout}s")


def mvnw_executable(project_dir: Path) -> str:
    if os.name == "nt":
        return str(project_dir / "mvnw.cmd")

    mvnw_path = project_dir / "mvnw"
    if mvnw_path.exists() and not os.access(mvnw_path, os.X_OK):
        os.chmod(mvnw_path, 0o755)
    return str(mvnw_path)


base_dir = Path(__file__).resolve().parent
postgres_dir = base_dir / "Foodie-app"

subprocess.run(["docker", "compose", "up", "-d"], cwd=postgres_dir, check=True)
wait_for_port("localhost", 5432)

services = [
    {"name": "svc-8080", "dir": base_dir / "Foodie-app", "port": 8080},
    {"name": "svc-8081", "dir": base_dir / "DS-Lab-NOC", "port": 8081},
    {"name": "svc-8082", "dir": base_dir / "Courier-Service", "port": 8082},
]

procs = [
    subprocess.Popen(
        [
            mvnw_executable(s["dir"]),
            "spring-boot:run",
            f"-Dspring-boot.run.arguments=--server.port={s['port']}",
        ],
        cwd=s["dir"],
    )
    for s in services
]

try:
    while True:
        time.sleep(1)
except KeyboardInterrupt:
    for p in procs:
        p.terminate()
    for p in procs:
        p.wait()