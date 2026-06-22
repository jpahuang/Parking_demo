"""Algorithm market runner.

Loads every .py in this directory and exposes its META dict + run(params, ctx) entry.
Usage:
    python runner.py list                       # list all algorithms
    python runner.py run <code>                 # run one algorithm (params from stdin JSON)
"""
import importlib.util
import json
import os
import sys
import time
import traceback
from pathlib import Path

ALGO_DIR = Path(__file__).parent


def discover():
    """Discover all .py files in the algorithms directory."""
    out = []
    for p in ALGO_DIR.glob("*.py"):
        if p.name.startswith("_") or p.name == "runner.py":
            continue
        try:
            spec = importlib.util.spec_from_file_location(p.stem, p)
            mod = importlib.util.module_from_spec(spec)
            spec.loader.exec_module(mod)
            meta = getattr(mod, "META", None)
            if not meta or not isinstance(meta, dict):
                continue
            meta.setdefault("code", p.stem)
            meta.setdefault("name", p.stem)
            meta.setdefault("description", "")
            meta.setdefault("author", "unknown")
            meta.setdefault("params", "{}")
            meta.setdefault("version", "1.0")
            meta["file"] = p.name
            out.append(meta)
        except Exception as e:
            out.append({
                "code": p.stem,
                "name": p.stem,
                "description": f"[load failed] {e}",
                "author": "error",
                "params": "{}",
                "version": "?",
                "file": p.name,
                "_error": str(e),
            })
    return sorted(out, key=lambda x: x["code"])


def run_one(code, params):
    """Run algorithm identified by `code` with given params dict."""
    target = ALGO_DIR / f"{code}.py"
    if not target.exists():
        return {"ok": False, "error": f"Algorithm file not found: {code}"}
    spec = importlib.util.spec_from_file_location(code, target)
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    if not hasattr(mod, "run"):
        return {"ok": False, "error": f"Algorithm {code} has no run() function"}
    t0 = time.time()
    try:
        ctx = {"_algo_dir": str(ALGO_DIR), "_code": code}
        result = mod.run(params or {}, ctx)
        dt_ms = int((time.time() - t0) * 1000)
        if not isinstance(result, dict):
            result = {"value": result}
        result.setdefault("ok", True)
        result.setdefault("duration_ms", dt_ms)
        return result
    except Exception as e:
        return {
            "ok": False,
            "error": str(e),
            "traceback": traceback.format_exc(),
            "duration_ms": int((time.time() - t0) * 1000),
        }


def main():
    if len(sys.argv) < 2:
        print("usage: runner.py list | run <code>", file=sys.stderr)
        sys.exit(1)
    cmd = sys.argv[1]
    if cmd == "list":
        print(json.dumps(discover(), ensure_ascii=False))
    elif cmd == "run":
        if len(sys.argv) < 3:
            print(json.dumps({"ok": False, "error": "missing code"}))
            sys.exit(1)
        code = sys.argv[2]
        params = {}
        if not sys.stdin.isatty():
            try:
                raw = sys.stdin.read().strip()
                if raw:
                    params = json.loads(raw)
            except Exception:
                pass
        print(json.dumps(run_one(code, params), ensure_ascii=False, default=str))
    else:
        print(json.dumps({"ok": False, "error": f"unknown cmd: {cmd}"}))
        sys.exit(1)


if __name__ == "__main__":
    main()
