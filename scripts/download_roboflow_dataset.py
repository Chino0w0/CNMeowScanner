"""Download the Roboflow YOLOv8 dataset used for INT8 calibration.

Usage:
    set ROBOFLOW_API_KEY=your_key
    python scripts/download_roboflow_dataset.py

The API key is read from the environment to avoid committing secrets.
"""

from __future__ import annotations

import os
from pathlib import Path

from roboflow import Roboflow

WORKSPACE = "coffees-workspace-50zjs"
PROJECT = "chinese-cat-classification"
VERSION = 3
FORMAT = "yolov8"


def main() -> None:
    api_key = os.environ.get("ROBOFLOW_API_KEY")
    if not api_key:
        raise SystemExit("Please set ROBOFLOW_API_KEY before running this script.")

    output_root = Path("datasets")
    output_root.mkdir(exist_ok=True)

    rf = Roboflow(api_key=api_key)
    project = rf.workspace(WORKSPACE).project(PROJECT)
    version = project.version(VERSION)
    dataset = version.download(FORMAT, location=str(output_root / PROJECT))

    print(f"Dataset downloaded to: {dataset.location}")
    print(f"Use data yaml: {Path(dataset.location) / 'data.yaml'}")


if __name__ == "__main__":
    main()
