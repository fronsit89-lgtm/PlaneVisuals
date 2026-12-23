"""PlaneLauncher: вход через Microsoft, установка и запуск Minecraft с PlaneVisuals."""
import json, shutil, subprocess, sys, threading, urllib.parse, urllib.request, webbrowser
import tkinter as tk
from http.server import BaseHTTPRequestHandler, HTTPServer
from pathlib import Path
from tkinter import messagebox

import minecraft_launcher_lib as mll

MC, LOADER = "1.21.4", "0.16.10"
PORT = 8765
REDIRECT = f"http://localhost:{PORT}/callback"
ROOT = Path(mll.utils.get_minecraft_directory()).parent / ".planevisuals"
CONFIG = ROOT / "launcher.json"
APP_DIR = Path(sys.executable if getattr(sys, "frozen", False) else __file__).resolve().parent


def load():
    try:
        return json.loads(CONFIG.read_text(encoding="utf-8"))
    except (OSError, ValueError):
        return {}


def save(config):
    ROOT.mkdir(parents=True, exist_ok=True)
    CONFIG.write_text(json.dumps(config), encoding="utf-8")


def browser_login(client_id):
    url, state, verifier = mll.microsoft_account.get_secure_login_data(client_id, REDIRECT)
    result = {}

    class Handler(BaseHTTPRequestHandler):
        def do_GET(self):
            if self.path.startswith("/callback"):
                result["url"] = f"http://localhost:{PORT}{self.path}"
            self.send_response(200)
            self.send_header("Content-Type", "text/html; charset=utf-8")
            self.end_headers()
            self.wfile.write("Готово, вернись в PlaneLauncher.".encode())

        def log_message(self, *args):
            pass

    with HTTPServer(("localhost", PORT), Handler) as server:
        server.timeout = 300
        webbrowser.open(url)
        server.handle_request()
    if "url" not in result:
        raise RuntimeError("Вход не завершён. Попробуй ещё раз.")
    code = mll.microsoft_account.parse_auth_code_url(result["url"], state)
    return mll.microsoft_account.complete_login(client_id, None, REDIRECT, code, verifier)


def get_account(client_id, status):
    config = load()
    account = None
    if config.get("refresh_token") and config.get("client_id") == client_id:
        status("Вхожу в аккаунт…")
        try:
            account = mll.microsoft_account.complete_refresh(client_id, None, REDIRECT, config["refresh_token"])
        except mll.exceptions.InvalidRefreshToken:
            pass
    if account is None:
        status("Войди в Microsoft в открывшемся браузере…")
        account = browser_login(client_id)
    if "name" not in account:
        raise RuntimeError("На этом аккаунте не найден Minecraft: Java Edition.")
    save({"client_id": client_id, "refresh_token": account["refresh_token"]})
    return account


def fetch(url):
    request = urllib.request.Request(url, headers={"User-Agent": "PlaneLauncher/2.0"})
    with urllib.request.urlopen(request, timeout=60) as response:
        return response.read()


def install_mods():
    mods = ROOT / "mods"
    mods.mkdir(parents=True, exist_ok=True)
    jars = sorted(APP_DIR.glob("planevisuals*.jar"))
    if jars:
        shutil.copyfile(jars[-1], mods / "planevisuals.jar")
    elif not (mods / "planevisuals.jar").exists():
        raise RuntimeError("Положи planevisuals-1.0.0.jar рядом с лаунчером.")
    if not list(mods.glob("fabric-api*.jar")):
        query = urllib.parse.urlencode({"game_versions": json.dumps([MC]), "loaders": json.dumps(["fabric"])})
        versions = json.loads(fetch(f"https://api.modrinth.com/v2/project/fabric-api/version?{query}"))
        file = next(f for f in versions[0]["files"] if f["primary"])
        (mods / file["filename"]).write_bytes(fetch(file["url"]))


def play(client_id, ram, status):
    account = get_account(client_id, status)
    ROOT.mkdir(parents=True, exist_ok=True)
    version = f"fabric-loader-{LOADER}-{MC}"
    callback = {"setStatus": status}
    status("Проверяю файлы игры (первый раз долго)…")
    mll.install.install_minecraft_version(MC, ROOT, callback=callback)
    runtime = mll.runtime.get_version_runtime_information(MC, ROOT)
    java = mll.runtime.get_executable_path(runtime["name"], ROOT)
    mll.fabric.install_fabric(MC, ROOT, loader_version=LOADER, callback=callback, java=java)
    install_mods()
    command = mll.command.get_minecraft_command(version, ROOT, {
        "username": account["name"], "uuid": account["id"], "token": account["access_token"],
        "executablePath": java, "jvmArguments": [f"-Xmx{ram}G"], "gameDirectory": str(ROOT),
        "launcherName": "PlaneLauncher",
    })
    status("Игра запущена!")
    with open(ROOT / "game.log", "w", encoding="utf-8") as log:
        code = subprocess.call(command, cwd=ROOT, stdout=log, stderr=log,
                               creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0))
    status("Игра закрыта" if code == 0 else f"Игра упала, лог: {ROOT / 'game.log'}")


def main():
    bg, fg, accent = "#101018", "#ffffff", "#8b5cf6"
    win = tk.Tk()
    win.title("PlaneLauncher")
    win.geometry("440x340")
    win.configure(bg=bg)
    tk.Label(win, text="PlaneVisuals", font=("Segoe UI", 26, "bold"), bg=bg, fg=accent).pack(pady=(18, 0))
    tk.Label(win, text=f"Minecraft {MC} • Fabric", bg=bg, fg="#aaaaaa").pack()
    tk.Label(win, text="Application (client) ID", bg=bg, fg=fg).pack(pady=(14, 2))
    client = tk.StringVar(value=load().get("client_id", ""))
    tk.Entry(win, textvariable=client, width=44, justify="center").pack()
    ram = tk.IntVar(value=4)
    tk.Scale(win, from_=2, to=8, orient="horizontal", variable=ram, label="Память, ГБ",
             length=220, bg=bg, fg=fg, highlightthickness=0).pack(pady=8)
    status = tk.StringVar(value="Готов к запуску")
    button = tk.Button(win, text="ИГРАТЬ", bg=accent, fg=fg, font=("Segoe UI", 16, "bold"), width=16)

    def ui(fn, *args):
        win.after(0, fn, *args)

    def work(client_id, memory):
        try:
            play(client_id, memory, lambda s: ui(status.set, s))
        except mll.exceptions.AzureAppNotPermitted:
            ui(status.set, "Приложение ещё не одобрено для Minecraft")
        except Exception as e:
            ui(status.set, "Ошибка")
            ui(messagebox.showerror, "PlaneLauncher", f"{type(e).__name__}: {e}")
        ui(lambda: button.config(state="normal"))

    def start():
        if not client.get().strip():
            messagebox.showwarning("PlaneLauncher", "Вставь Application (client) ID.")
            return
        button.config(state="disabled")
        threading.Thread(target=work, args=(client.get().strip(), ram.get()), daemon=True).start()

    button.config(command=start)
    button.pack(pady=6)
    tk.Label(win, textvariable=status, bg=bg, fg=fg, wraplength=420).pack()
    win.mainloop()


if __name__ == "__main__":
    main()
