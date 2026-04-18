from __future__ import annotations

import os


DEVICE_TARGET = os.getenv("AI_DEVICE_TARGET", "CPU").upper()
MODEL_VERSION = "heuristic-v1"
