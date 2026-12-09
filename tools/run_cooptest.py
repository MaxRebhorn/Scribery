"""Zwei Spieler am selben Uebersetzungstisch (Fabric): startet einen lokalen Testserver und zwei Clients (CoopA, CoopB),
laesst sie die Rollen aus client/CoopTest spielen und gibt alle [cooptest]-Zeilen aus. Aufruf: python tools/run_cooptest.py
Alles liegt unter run-cooptest/ (eigene Welt, eigene Optionen); die normalen Welten bleiben unberuehrt."""
import hashlib, json, os, shutil, subprocess, sys, time, uuid

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
BASE = os.path.join(ROOT, "run-cooptest")
GRADLE = os.path.join(ROOT, "gradlew.bat" if os.name == "nt" else "gradlew")


def offline_uuid(name):
    return str(uuid.UUID(bytes=hashlib.md5(("OfflinePlayer:" + name).encode("utf-8")).digest()[:16], version=3))


def prepare():
    if os.path.isdir(BASE):
        for name in os.listdir(BASE):   # nur den Inhalt, der Ordner selbst kann von einer Shell gehalten sein
            path = os.path.join(BASE, name)
            shutil.rmtree(path, ignore_errors=True) if os.path.isdir(path) else os.remove(path)
    server = os.path.join(BASE, "server")
    os.makedirs(server, exist_ok=True)
    for d in ("a", "b"):
        os.makedirs(os.path.join(BASE, d), exist_ok=True)
    shutil.copy(os.path.join(ROOT, "run-fabric", "eula.txt"), os.path.join(server, "eula.txt"))
    with open(os.path.join(server, "server.properties"), "w") as f:
        f.write("online-mode=false\nenforce-secure-profile=false\nserver-port=25599\nlevel-type=minecraft\\:flat\n"
                "gamemode=survival\nforce-gamemode=true\ndifficulty=peaceful\nspawn-monsters=false\nspawn-protection=0\n"
                "max-tick-time=-1\nview-distance=6\nsimulation-distance=6\n")
    with open(os.path.join(server, "ops.json"), "w") as f:
        json.dump([{"uuid": offline_uuid(n), "name": n, "level": 4, "bypassesPlayerLimit": False} for n in ("CoopA", "CoopB")], f)


JAVA = "C:/Program Files/Eclipse Adoptium/jdk-21.0.13.9-hotspot/bin/java.exe"
if not os.path.exists(JAVA):
    JAVA = shutil.which("java") or "java"
CFG = os.path.join(ROOT, "fabric", ".gradle", "loom-cache", "launch.cfg")
ARGS = os.path.join(ROOT, "fabric", "build", "loom-cache", "argFiles")


def start(task, logname):
    """Startet das Spiel direkt mit der Befehlszeile, die Loom fuer diese Konfiguration schreibt (Gradle selbst
    blockiert sich, wenn mehrere Laeufe gleichzeitig starten). Vorher einmal ':fabric:classes' bauen."""
    role = {"runCooptestServer": "server", "runCooptestA": "A", "runCooptestB": "B"}[task]
    env, main, folder = ("server", "net.fabricmc.loader.impl.launch.knot.KnotServer", "server") if role == "server" else         ("client", "net.fabricmc.loader.impl.launch.knot.KnotClient", role.lower())
    cmd = [JAVA, "-Dfabric.dli.config=" + CFG, "-Dfabric.dli.env=" + env, "-Dfabric.dli.main=" + main,
           "-Dscribery.cooptest=" + role, "@" + os.path.join(ARGS, task), "-Dfile.encoding=UTF-8",
           "net.fabricmc.devlaunchinjector.Main"]
    cmd += ["nogui", "--nogui"] if role == "server" else ["--username", "Coop" + role, "--quickPlayMultiplayer", "localhost:25599"]
    log = open(os.path.join(BASE, logname), "w", encoding="utf-8", errors="replace")
    p = subprocess.Popen(cmd, cwd=os.path.join(BASE, folder), stdout=log, stderr=subprocess.STDOUT)
    return p, log


def kill(p):
    if p.poll() is None:
        if os.name == "nt":
            subprocess.run(["taskkill", "/T", "/F", "/PID", str(p.pid)], capture_output=True)
        else:
            p.kill()


def main():
    prepare()
    server, slog = start("runCooptestServer", "server.out")
    try:
        deadline = time.time() + 300
        ready = False
        while time.time() < deadline and not ready:
            time.sleep(3)
            try:
                text = open(os.path.join(BASE, "server.out"), encoding="utf-8", errors="replace").read()
            except OSError:
                continue
            ready = "Tisch bei" in text
            if server.poll() is not None:
                print("Server ist beendet:\n" + text[-3000:])
                return 2
        if not ready:
            print("Server wurde nicht bereit")
            return 2
        print("Server bereit, starte Clients ...", flush=True)
        a, alog = start("runCooptestA", "a.out")
        time.sleep(20)
        b, blog = start("runCooptestB", "b.out")
        end = time.time() + 900

        def finished(name):
            try:
                return "fertig:" in open(os.path.join(BASE, name, "logs", "latest.log"), encoding="utf-8", errors="replace").read()
            except OSError:
                return False

        while time.time() < end and not (finished("a") and finished("b")):
            if a.poll() is not None and b.poll() is not None:
                break   # beide Spiele sind weg, ohne fertig zu melden
            time.sleep(5)
        print("Clients fertig nach %d s (A beendet: %s, B beendet: %s)" % (time.time() - (end - 900), a.poll(), b.poll()), flush=True)
        time.sleep(3)
        for p in (a, b):
            kill(p)
    finally:
        kill(server)
    bad = 0
    for name in ("a", "b"):
        path = os.path.join(BASE, name, "logs", "latest.log")
        print("=== Spieler " + name.upper() + " ===")
        try:
            for line in open(path, encoding="utf-8", errors="replace"):
                if "[cooptest" in line:
                    print(line.rstrip()[line.find("[cooptest"):])
                    bad += "FEHLER" in line
        except OSError:
            print("kein Log")
            bad += 1
    print("Ergebnis:", "ALLES OK" if bad == 0 else str(bad) + " Fehler")
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main())
