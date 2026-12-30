import json
import tempfile
import unittest
from pathlib import Path

from compat_test import place_bots, tank_royale_position


class StartPositionsTest(unittest.TestCase):

    def test_heading_becomes_tank_royale_direction(self):
        directions = {0: "90", 90: "0", 180: "270", 270: "180", 45: "45", 350: "100"}
        for heading, direction in directions.items():
            self.assertEqual(f"200,150.5,{direction}", tank_royale_position(f"200,150.5,{heading}"))

    def test_every_config_of_a_bot_gets_its_own_position(self):
        with tempfile.TemporaryDirectory() as temporary_directory:
            first, second = (Path(temporary_directory) / name for name in ("Bot", "Bot-2"))
            first.mkdir()
            second.mkdir()
            for config in (first / "Bot.json", second / "Bot.json", second / "Bot-2.json"):
                config.write_text(json.dumps({"name": "Bot"}), encoding="utf-8")

            place_bots([first, second], "100,200,0;300,400,90")

            def position(config):
                return json.loads(config.read_text(encoding="utf-8"))["initialPosition"]
            self.assertEqual("100,200,90", position(first / "Bot.json"))
            self.assertEqual("300,400,0", position(second / "Bot.json"))
            self.assertEqual("300,400,0", position(second / "Bot-2.json"))

    def test_each_robot_needs_a_position(self):
        with self.assertRaises(ValueError):
            place_bots([Path("one"), Path("two")], "100,200,0")


if __name__ == "__main__":
    unittest.main()
