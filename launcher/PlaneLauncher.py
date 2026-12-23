"""PlaneVisuals Launcher: ставит Fabric, Fabric API и PlaneVisuals в отдельный профиль официального лаунчера."""
import json, os, shutil, sys, threading, urllib.parse, urllib.request
import tkinter as tk
from datetime import datetime, timezone
from pathlib import Path
from tkinter import filedialog, messagebox

MC, LOADER = "1.21.4", "0.16.10"
VERSION_ID = f"fabric-loader-{LOADER}-{MC}"


def minecraft_dir():
    if sys.platform == "win32":
        return Path(os.environ["APPDATA"]) / ".minecraft"
    if sys.platform == "darwin":
        return Path.home() / "Library/Application Support/minecraft"
    return Path.home() / ".minecraft"


def fetch(url):
    req = urllib.request.Request(url, headers={"User-Agent": "PlaneLauncher/1.0"})
    with urllib.request.urlopen(req, timeout=30) as r:
        return r.read()


def install(jar, ram, status, root=None):
    root = root or minecraft_dir()
    profiles_file = root / "launcher_profiles.json"
    if not profiles_file.exists():
        raise RuntimeError("Сначала один раз запусти официальный Minecraft Launcher и закрой его.")

    status("Ставлю Fabric…")
    profile = fetch(f"https://meta.fabricmc.net/v2/versions/loader/{MC}/{LOADER}/profile/json")
    version_dir = root / "versions" / VERSION_ID
    version_dir.mkdir(parents=True, exist_ok=True)
    (version_dir / f"{VERSION_ID}.json").write_bytes(profile)

    game_dir = root / "planevisuals"
    mods = game_dir / "mods"
    mods.mkdir(parents=True, exist_ok=True)

    status("Скачиваю Fabric API…")
    query = urllib.parse.urlencode({"game_versions": json.dumps([MC]), "loaders": json.dumps(["fabric"])})
    versions = json.loads(fetch(f"https://api.modrinth.com/v2/project/fabric-api/version?{query}"))
    file = next(f for f in versions[0]["files"] if f["primary"])
    data = fetch(file["url"])
    for old in mods.glob("fabric-api*.jar"):
        old.unlink()
    (mods / file["filename"]).write_bytes(data)

    status("Копирую PlaneVisuals…")
    for old in mods.glob("planevisuals*.jar"):
        if old.resolve() != Path(jar).resolve():
            old.unlink()
    target = mods / "planevisuals.jar"
    if target.resolve() != Path(jar).resolve():
        shutil.copyfile(jar, target)

    status("Создаю профиль…")
    shutil.copyfile(profiles_file, root / "launcher_profiles.backup.json")
    config = json.loads(profiles_file.read_text(encoding="utf-8"))
    now = datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%S.000Z")
    config.setdefault("profiles", {})["planevisuals"] = {
        "name": "PlaneVisuals", "type": "custom", "icon": "Diamond_Block",
        "created": now, "lastUsed": now, "lastVersionId": VERSION_ID,
        "gameDir": str(game_dir), "javaArgs": f"-Xmx{ram}G",
    }
    profiles_file.write_text(json.dumps(config, indent=2), encoding="utf-8")
    status("Готово! Открой Minecraft Launcher и выбери профиль PlaneVisuals.")


def main():
    bg, fg, accent = "#101018", "#ffffff", "#8b5cf6"
    win = tk.Tk()
    win.title("PlaneVisuals Launcher")
    win.geometry("440x330")
    win.configure(bg=bg)
    tk.Label(win, text="PlaneVisuals", font=("Segoe UI", 26, "bold"), bg=bg, fg=accent).pack(pady=(18, 0))
    tk.Label(win, text=f"Minecraft {MC} • Fabric", bg=bg, fg="#aaaaaa").pack()

    jar = tk.StringVar()
    found = sorted(Path(sys.executable if getattr(sys, "frozen", False) else __file__).resolve().parent.glob("planevisuals*.jar"))
    if found:
        jar.set(str(found[0]))
    tk.Button(win, text="Выбрать .jar мода", command=lambda: jar.set(
        filedialog.askopenfilename(filetypes=[("Mod", "*.jar")]) or jar.get())).pack(pady=(14, 4))
    tk.Label(win, textvariable=jar, bg=bg, fg="#aaaaaa", wraplength=400).pack()

    ram = tk.IntVar(value=4)
    tk.Scale(win, from_=2, to=8, orient="horizontal", variable=ram, label="Память, ГБ",
             length=220, bg=bg, fg=fg, highlightthickness=0).pack(pady=6)
    status = tk.StringVar(value="Закрой Minecraft Launcher перед установкой")
    button = tk.Button(win, text="УСТАНОВИТЬ", bg=accent, fg=fg, font=("Segoe UI", 14, "bold"), width=18)

    def ui(fn, *args):
        win.after(0, fn, *args)

    def work(path, memory):
        try:
            install(path, memory, lambda s: ui(status.set, s))
        except Exception as e:
            ui(status.set, "Ошибка")
            ui(messagebox.showerror, "PlaneVisuals", str(e))
        ui(lambda: button.config(state="normal"))

    def start():
        if not Path(jar.get()).is_file():
            messagebox.showwarning("PlaneVisuals", "Выбери .jar файл мода.")
            return
        button.config(state="disabled")
        threading.Thread(target=work, args=(jar.get(), ram.get()), daemon=True).start()

    button.config(command=start)
    button.pack(pady=6)
    tk.Label(win, textvariable=status, bg=bg, fg=fg, wraplength=420).pack()
    win.mainloop()


if __name__ == "__main__":
    main()
