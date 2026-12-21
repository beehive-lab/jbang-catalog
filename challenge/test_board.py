import json
import unittest
from pathlib import Path
from tempfile import TemporaryDirectory

from board import ROOT, load, render, validate


class ChallengeTest(unittest.TestCase):
    def setUp(self):
        self.report = load(ROOT / "results/reference/rtx4090-cuda.json")

    def test_board(self):
        board = render()
        self.assertIn(self.report["gpu"], board)
        self.assertIn("Community reports", board)
        self.assertIn("Independently reproduced", board)

    def test_invalid_metadata(self):
        for key, value in (("wrong", True), ("format", True), ("arch", "line\nbreak"),
                           ("gpu", "<img src=x>"), ("backend", "CPU"), ("results", [])):
            with self.subTest(key=key), self.assertRaises(ValueError):
                validate({**self.report, key: value})

    def test_invalid_samples(self):
        for key, value in (("outputs", 0), ("gpuNs", [1]), ("cpuNs", [True] * 7),
                           ("transferNs", -1), ("gpuFirstNs", 0), ("checksum", 12)):
            with self.subTest(key=key), self.assertRaises(ValueError):
                samples = list(self.report["results"])
                samples[0] = {**samples[0], key: value}
                validate({**self.report, "results": samples})

    def test_duplicate_keys(self):
        with TemporaryDirectory() as tmp:
            path = Path(tmp) / "run.json"
            path.write_text('{"format":2,' + json.dumps(self.report)[1:])
            with self.assertRaises(ValueError):
                load(path)
