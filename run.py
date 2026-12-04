"""
SehatSetu - Application Launcher (Java Spring Boot Backend)
Runs the Java Spring Boot full-stack server on http://127.0.0.1:8000
"""

import os
import secrets
import subprocess

if __name__ == "__main__":
    root_dir = os.path.dirname(os.path.abspath(__file__))
    java_backend_dir = os.path.join(root_dir, "java-backend")
    mvnw_path = os.path.join(java_backend_dir, "mvnw.cmd")

    env = os.environ.copy()
    if not env.get("SEHATSETU_JWT_SECRET"):
        # Generate an ephemeral per-run secret when launching locally without an explicit env var
        env["SEHATSETU_JWT_SECRET"] = secrets.token_urlsafe(48)
        jwt_note = "Generated ephemeral local SEHATSETU_JWT_SECRET for this session"
    else:
        jwt_note = "Using SEHATSETU_JWT_SECRET from environment"

    print("=" * 60)
    print("  SehatSetu - Better Care. Simpler Healthcare. (Java Backend)")
    print("=" * 60)
    print("  Starting SehatSetu Java Spring Boot Platform...")
    print("  URL: http://127.0.0.1:8000")
    print(f"  Auth: {jwt_note}")
    print("=" * 60)
    print("  Pre-seeded Demo Accounts:")
    print("  * Patient:  aarav.singh@gmail.com     / Patient@123")
    print("  * Doctor:   ananya.sharma@sehatsetu.in / Doctor@123")
    print("  * Admin:    admin@sehatsetu.in         / Admin@123")
    print("=" * 60)

    cmd = [mvnw_path, "spring-boot:run"]
    subprocess.run(cmd, cwd=java_backend_dir, env=env)
