"""Stable entry points called from Kotlin through Chaquopy."""

from __future__ import annotations

import pymob_runtime


def run_file(script_path: str, project_dir: str, worlds_dir: str) -> int:
    return pymob_runtime.run_file(script_path, project_dir, worlds_dir)


def stop() -> bool:
    return pymob_runtime.stop()
