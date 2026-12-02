"""Generate builder/validator fixtures consumed by the application's desktop tests."""
import argparse
import base64
import copy
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "scripts"))
sys.dont_write_bytecode = True
import build_deck as builder


def write_judgment_archive(output):
    image = output / "judgment_local.png"
    # A real 1×1 RGB PNG. Keep the original bytes for the application's extraction assertion.
    with image.open("xb") as stream:
        stream.write(base64.b64decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAIAAACQd1PeAAAADElEQVR4nGMwnnkGAAKbAZnxMlgqAAAAAElFTkSuQmCC"
        ))
    card = {
        "type": "TRUE_FALSE",
        "front": "A rectangle can have three sides.",
        "answer": False,
        "explanation": "A rectangle has four sides.",
        "media": [{"id": "rectangle_image", "type": "IMAGE", "sourcePath": str(image)}],
        "mediaTarget": "back",
    }
    plan = {"knowledgeBases": [{"name": "Geometry", "decks": [
        {"name": "Shapes", "cards": [card]},
    ]}]}
    sources = {}
    data = builder.build(plan, sources)
    archive = builder.write_archive(output / "judgment_local.lumecard", data, sources)
    builder.inspect_archive(archive)


def write_fixtures(output):
    output = Path(output)
    output.mkdir(parents=True, exist_ok=True)
    valid = builder.build(builder.load(ROOT / "examples/plan.json"))
    valid["cards"].append(dict(valid["cards"][0], id="card_reversed", type="REVERSED"))
    cases = [("generated", valid, True)]
    maximum = copy.deepcopy(valid)
    for collection in ("knowledgeBases", "decks", "cards"):
        maximum[collection][0]["version"] = builder.LONG_MAX
    # Older skills omitted explanations for their supported card types.
    for card in maximum["cards"]:
        if card["type"] != "TRUE_FALSE":
            card.pop("explanation", None)
    cases.append(("long_max", maximum, True))

    def image_card(data):
        for card in data["cards"]:
            if card.get("media"):
                return card
        raise AssertionError("generated plan must contain an image card")

    # https image-host URL is a valid source and must survive the Kotlin importer.
    image_https = copy.deepcopy(valid)
    image_card(image_https)["media"][0]["filePath"] = "https://example.com/diagram.png"
    cases.append(("image_https", image_https, True))

    # Per-image alignment and the compression flag must survive the round trip unchanged.
    image_alignment = copy.deepcopy(valid)
    entry = image_card(image_alignment)["media"][0]
    entry["alignment"] = "end"
    entry["compress"] = False
    cases.append(("image_alignment", image_alignment, True))

    # An unknown alignment is a skill-validator error only: the app stays lenient at read time so a
    # hand-edited or future value degrades to centered instead of dropping the image. This is not a
    # shared contract case, so it is asserted in the Python suite rather than here.

    # A Media element without its required id must be rejected by both sides.
    image_missing_id = copy.deepcopy(valid)
    del image_card(image_missing_id)["media"][0]["id"]
    cases.append(("image_missing_id", image_missing_id, False))

    # The explanation is optional but must reach the app on a choice card, and must never be
    # folded into `back` (every back line there is parsed as an option).
    explained = copy.deepcopy(valid)
    choice = next(c for c in explained["cards"] if c.get("type") == "MULTIPLE_CHOICE")
    choice["explanation"] = "    val items = mutableListOf(1)\n\n只读接口允许底层集合继续变化。🧠"
    cases.append(("explanation_choice", explained, True))

    for name, field, value in (("judgment_invalid_answer", "back", "yes"),
                               ("judgment_missing_reason", "explanation", None),
                               ("judgment_invisible_statement", "front", "\u200b"),
                               ("judgment_invisible_reason", "explanation", "\U0001D173\U000E0001")):
        data = copy.deepcopy(valid)
        judgment = next(c for c in data["cards"] if c["type"] == "TRUE_FALSE")
        if value is None:
            judgment.pop(field)
        else:
            judgment[field] = value
        cases.append((name, data, False))

    # No oversized-explanation case here on purpose: the app's share import path (importData)
    # applies no length caps to any card text field, including front/back. Only the scoped object
    # transfer path calls ObjectExportBuilder.validate. Asserting rejection on both sides would
    # encode a contract the app does not actually have.
    for name, field, value in (("device_object", "deviceId", {}),
                               ("device_number", "deviceId", 123),
                               ("backup_version", "backupFormatVersion", 99)):
        data = copy.deepcopy(valid)
        data[field] = value
        cases.append((name, data, False))
    for collection in ("knowledgeBases", "decks", "cards"):
        data = copy.deepcopy(valid)
        data[collection][0]["version"] = builder.LONG_MAX + 1
        cases.append((collection + "_overflow", data, False))
    manifest = []
    for name, data, accepted in cases:
        try:
            builder.validate(data)
            validated = True
        except ValueError:
            validated = False
        if validated != accepted:
            raise AssertionError("unexpected validator result: " + name)
        filename = name + ".json"
        builder.write_new(output / filename, data)
        manifest.append({"file": filename, "accepted": accepted})
    builder.write_new(output / "manifest.json", {"cases": manifest})
    write_judgment_archive(output)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("output", help="directory for new fixture files")
    write_fixtures(parser.parse_args().output)
