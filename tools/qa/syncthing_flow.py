"""Exercise a packaged MinSync JAR with two isolated, loopback-only Syncthing peers."""
import argparse
import contextlib
import copy
import hashlib
import json
import os
from pathlib import Path
import socket
import subprocess
import tempfile
import time
import urllib.error
import urllib.request
import xml.etree.ElementTree as ET
import zipfile

ROLES = ("pc", "android")


def wait_for(check, description, seconds=80):
    deadline = time.monotonic() + seconds
    while time.monotonic() < deadline:
        if check():
            return
        time.sleep(0.4)
    raise RuntimeError("Timeout: " + description)


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def inventory(directory):
    return {p.relative_to(directory).as_posix(): digest(p)
            for p in directory.rglob("*") if p.is_file() and ".stfolder" not in p.parts
            and p.name != ".stignore" and not p.name.startswith(".syncthing.")}


class Session:
    def __init__(self, args):
        self.args = args
        self.root = Path(tempfile.mkdtemp(prefix="minsync-", dir=args.work)).resolve()
        self.nodes = {}
        self.env = {k: v for k, v in os.environ.items() if not k.startswith("ST")}
        self.env.update(TEMP=str(self.root), TMP=str(self.root), STNODEFAULTFOLDER="1")
        self.env["JAVA_TOOL_OPTIONS"] = "-XX:-UsePerfData"
        self.java_options = ["-Djava.io.tmpdir=" + str(self.root), "-Duser.home=" + str(self.root)]
        self.flags = subprocess.CREATE_NO_WINDOW if os.name == "nt" else 0
        self.classpath = os.pathsep.join(map(str, [self.root, args.mod, args.game]))

    def prepare(self):
        with contextlib.ExitStack() as sockets:
            ports = []
            for _ in range(4):
                sock = sockets.enter_context(socket.socket())
                sock.bind(("127.0.0.1", 0))
                ports.append(sock.getsockname()[1])
            for i, role in enumerate(ROLES):
                home = self.root / role / "node"
                home.mkdir(parents=True)
                subprocess.run([self.args.syncthing, "generate", "--home", home, "--no-port-probing"],
                               cwd=self.root, env=self.env, check=True, stdout=subprocess.DEVNULL)
                tree = ET.parse(home / "config.xml")
                self.nodes[role] = dict(tree=tree, home=home, gui=ports[2*i], tcp=ports[2*i+1],
                                        id=tree.find("device").get("id"), key=tree.findtext("gui/apikey"))
            for role, peer in (ROLES, ROLES[::-1]):
                node, other = self.nodes[role], self.nodes[peer]
                config = node["tree"].getroot()
                for old in config.findall("folder"):
                    config.remove(old)
                shared = self.root / role / "shared"
                shared.mkdir()
                folder = copy.deepcopy(config.find("defaults/folder"))
                folder.attrib.update(id="campaign", label="QA", path=str(shared), rescanIntervalS="2")
                for element in folder.findall("device"):
                    folder.remove(element)
                for device in (node, other):
                    ET.SubElement(folder, "device", id=device["id"])
                config.insert(0, folder)
                remote = ET.SubElement(config, "device", id=other["id"], name=peer)
                ET.SubElement(remote, "address").text = "tcp://127.0.0.1:" + str(other["tcp"])
                config.find("gui/address").text = "127.0.0.1:" + str(node["gui"])
                for name in ("globalAnnounceEnabled", "localAnnounceEnabled", "relaysEnabled",
                             "natEnabled", "startBrowser", "crashReportingEnabled"):
                    config.find("options/" + name).text = "false"
                config.find("options/listenAddress").text = "tcp://127.0.0.1:" + str(node["tcp"])
                config.find("options/urAccepted").text = "-1"
                config.find("options/reconnectionIntervalS").text = "2"
                node["tree"].write(node["home"] / "config.xml", encoding="utf-8")
        subprocess.run([self.args.javac, "-encoding", "UTF-8", "-cp", self.classpath, "-d", self.root,
                        Path(__file__).with_name("TransportProbe.java").resolve()], check=True, env=self.env)

    def api(self, role, path, data=None, method=None):
        n = self.nodes[role]
        req = urllib.request.Request("http://127.0.0.1:" + str(n["gui"]) + "/rest/" + path,
                                     data=None if data is None else json.dumps(data).encode(), method=method,
                                     headers={"X-API-Key": n["key"], "Content-Type": "application/json"})
        with urllib.request.urlopen(req, timeout=5) as response:
            body = response.read()
            return json.loads(body) if body.strip() else None

    def start(self, role):
        n = self.nodes[role]
        with (self.root / role / "node.log").open("ab") as log:
            n["proc"] = subprocess.Popen([self.args.syncthing, "serve", "--home", n["home"],
                                          "--no-restart", "--no-browser", "--no-upgrade", "--log-file=-"],
                                         cwd=self.root, env=self.env, creationflags=self.flags, stdout=log, stderr=log)
        def ready():
            if n["proc"].poll() is not None:
                raise RuntimeError(role + " Syncthing exited")
            try:
                return self.api(role, "system/status")["myID"] == n["id"]
            except (OSError, urllib.error.URLError):
                return False
        wait_for(ready, role + " startup")

    def stop(self, role):
        p = self.nodes[role].get("proc")
        if p and p.poll() is None:
            try:
                self.api(role, "system/shutdown", method="POST")
            except (OSError, urllib.error.URLError):
                pass
            try:
                p.wait(10)
            except subprocess.TimeoutExpired:
                p.kill()
                p.wait()

    def settle(self):
        for role in ROLES:
            self.api(role, "db/scan?folder=campaign", method="POST")
        def caught_up():
            for role, peer in (ROLES, ROLES[::-1]):
                other = self.nodes[peer]["id"]
                if not self.api(role, "system/connections")["connections"].get(other, {}).get("connected"):
                    return False
                state = self.api(role, "db/status?folder=campaign")
                if state["state"] != "idle" or state["needTotalItems"] or state["pullErrors"]:
                    return False
                progress = self.api(role, "db/completion?folder=campaign&device=" + other)
                if progress["completion"] != 100 or progress["needItems"] or progress["remoteState"] != "valid":
                    return False
            return inventory(self.root/"pc/shared") == inventory(self.root/"android/shared")
        wait_for(caught_up, "Syncthing delivery and matching bytes", 110)

    def probe(self, role, action, *args):
        subprocess.run([self.args.java, *self.java_options, "-cp", self.classpath, "mas.TransportProbe",
                        self.root / role, role, action, *args], cwd=self.root, env=self.env, check=True)

    def seed(self, role):
        # Only campaign saves are needed. Never import settings or mod paths from the fixture.
        target = self.root / role / "profile" / "saves"
        target.mkdir(parents=True)
        with zipfile.ZipFile(self.args.campaign) as archive:
            for name in archive.namelist():
                path = Path(name)
                if len(path.parts) == 2 and path.parts[0] == "saves" and path.suffix == ".msav":
                    (target / path.name).write_bytes(archive.read(name))
        if not list(target.glob("*.msav")):
            raise ValueError("Supply a campaign ZIP containing saves/*.msav")

    def flow(self):
        sender, receiver = (ROLES if self.args.sender == "pc" else ROLES[::-1])
        self.seed(sender)
        for role in ROLES:
            self.probe(role, "link")
        if self.args.scenario in ("manifest-first", "payload-first"):
            ext, hidden = ("zip", "json") if self.args.scenario == "manifest-first" else ("json", "zip")
            pattern = "/MinSync/" + sender + "/slot-a." + ext
            self.api(sender, "db/ignores?folder=campaign", {"ignore": [pattern]})
            self.probe(sender, "edit", "arrived")
            self.probe(sender, "publish")
            self.api(sender, "db/scan?folder=campaign", method="POST")
            outbox = self.root / receiver / "shared/MinSync" / sender
            wait_for(lambda: (outbox / ("slot-a." + hidden)).exists(), "first half of package")
            assert not (outbox / ("slot-a." + ext)).exists()
            before = inventory(self.root / receiver / "profile/saves")
            self.probe(receiver, "expect", "mas-error-incomplete")
            assert inventory(self.root / receiver / "profile/saves") == before
            self.api(sender, "db/ignores?folder=campaign", {"ignore": []})
            self.settle()
            self.probe(receiver, "import")
            self.probe(receiver, "idle")
            self.probe(receiver, "check", "arrived")
            print("PASS: partial delivery blocked, retried and applied once", flush=True)
            return
        fresh_campaign = self.args.scenario in ("fresh-local", "fresh-remote")
        if fresh_campaign:
            self.seed(receiver)
            self.probe(sender, "edit", "first")
            self.probe(receiver, "edit", "second")
            self.probe(sender, "publish")
            self.settle()
        elif self.args.scenario in ("offline-first", "opposite-choices"):
            self.seed(receiver)
            self.stop(receiver)
            self.probe(sender, "edit", "first")
            self.probe(receiver, "edit", "second")
            for role in ROLES:
                self.probe(role, "publish")
            self.start(receiver)
            self.settle()
        else:
            self.probe(sender, "edit", "first")
            self.probe(sender, "publish")
            self.settle()
            self.probe(receiver, "import")
            self.probe(receiver, "check", "first")
            self.probe(receiver, "idle")
            assert inventory(self.root/sender/"profile/saves") == inventory(self.root/receiver/"profile/saves")
            self.probe(receiver, "edit", "returned")
            self.probe(receiver, "publish")
            self.settle()
            self.probe(sender, "import")
            self.probe(sender, "check", "returned")
            for role in ROLES:
                assert list((self.root/role/"profile/minsync-backups/AutoSync").glob("*.zip"))
            print("PASS: round trip, two verified backups, exact save bytes and idempotent restart", flush=True)
            self.stop(receiver)
            for role in ROLES:
                self.probe(role, "edit", role)
                self.probe(role, "publish")
            self.start(receiver)
            self.settle()
        for role in ((receiver,) if fresh_campaign else ROLES):
            self.probe(role, "expect", "mas-review-needed")
        self.stop(sender)
        if self.args.scenario == "opposite-choices":
            for role in ROLES:
                self.probe(role, "choose", role)
                self.probe(role, "import")
            self.start(sender)
            self.settle()
            for role in ROLES:
                self.probe(role, "expect", "mas-review-needed")
                self.probe(role, "check", "first" if role == sender else "second")
            print("PASS: opposite offline choices preserved each campaign and reopened the comparison", flush=True)
            self.stop(sender)
        winner = receiver if self.args.scenario == "fresh-local" else sender
        self.probe(receiver, "choose", winner)
        self.probe(receiver, "import")
        expected = "second" if winner == receiver else "first"
        self.probe(receiver, "check", sender if self.args.scenario == "handoff" else expected)
        self.probe(receiver, "edit", "continued offline")
        self.start(sender)
        self.settle()
        self.probe(sender, "import")
        self.settle()
        self.probe(receiver, "import")
        self.probe(receiver, "check", "continued offline")
        self.probe(receiver, "publish")
        self.settle()
        self.probe(sender, "import")
        self.probe(sender, "check", "continued offline")
        print("PASS: explicit conflict choice offline, reconnection, receipt and later progress", flush=True)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for arg in ("work", "game", "mod", "campaign"):
        parser.add_argument("--" + arg, type=lambda s: Path(s).resolve(), required=True)
    for binary in ("syncthing", "java", "javac"):
        parser.add_argument("--" + binary, default=binary)
    parser.add_argument("--sender", choices=ROLES, default="pc")
    parser.add_argument("--scenario", choices=("handoff", "offline-first", "opposite-choices", "manifest-first", "payload-first", "fresh-local", "fresh-remote"), default="handoff")
    args = parser.parse_args()
    test = Session(args)
    print("Private test directory:", test.root, flush=True)
    try:
        test.prepare()
        for role in ROLES:
            test.start(role)
        test.flow()
    finally:
        for role in test.nodes:
            test.stop(role)
