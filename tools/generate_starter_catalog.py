#!/usr/bin/env python3
"""Generate offline starter product packs for MyStock (CSV + JSON, no paid APIs)."""
from __future__ import annotations

import csv
import json
from pathlib import Path

CATALOGS: dict[str, dict[str, list[dict]]] = {
    "BOOK_STATIONERY": {
        "NCERT & School Textbooks": [
            {"name": "NCERT Maths Class 10", "baseUnit": "book", "bundleUnitName": "set", "bundleMultiplier": 1, "minStockAlert": 10},
            {"name": "NCERT Science Class 10", "baseUnit": "book", "bundleUnitName": "set", "bundleMultiplier": 1, "minStockAlert": 10},
            {"name": "NCERT English Class 10", "baseUnit": "book", "bundleUnitName": "set", "bundleMultiplier": 1, "minStockAlert": 10},
            {"name": "NCERT Social Science Class 10", "baseUnit": "book", "bundleUnitName": "set", "bundleMultiplier": 1, "minStockAlert": 10},
            {"name": "NCERT Hindi Class 10", "baseUnit": "book", "bundleUnitName": "set", "bundleMultiplier": 1, "minStockAlert": 8},
            {"name": "NCERT Maths Class 12", "baseUnit": "book", "bundleUnitName": "set", "bundleMultiplier": 1, "minStockAlert": 8},
            {"name": "NCERT Physics Class 12", "baseUnit": "book", "bundleUnitName": "set", "bundleMultiplier": 1, "minStockAlert": 8},
            {"name": "NCERT Chemistry Class 12", "baseUnit": "book", "bundleUnitName": "set", "bundleMultiplier": 1, "minStockAlert": 8},
            {"name": "NCERT Biology Class 12", "baseUnit": "book", "bundleUnitName": "set", "bundleMultiplier": 1, "minStockAlert": 8},
            {"name": "School Textbook Class 1–8 (Assorted)", "baseUnit": "book", "bundleUnitName": "set", "bundleMultiplier": 5, "minStockAlert": 15},
        ],
        "Private Publisher Guides": [
            {"name": "RD Sharma Maths Class 10", "baseUnit": "book", "bundleUnitName": "set", "bundleMultiplier": 1, "minStockAlert": 6},
            {"name": "RS Aggarwal Maths Class 10", "baseUnit": "book", "bundleUnitName": "set", "bundleMultiplier": 1, "minStockAlert": 6},
            {"name": "HC Verma Concepts of Physics Part 1", "baseUnit": "book", "bundleUnitName": "set", "bundleMultiplier": 1, "minStockAlert": 5},
            {"name": "Pradeep's Chemistry Class 12", "baseUnit": "book", "bundleUnitName": "set", "bundleMultiplier": 1, "minStockAlert": 5},
            {"name": "Evergreen Science Class 10", "baseUnit": "book", "bundleUnitName": "set", "bundleMultiplier": 1, "minStockAlert": 6},
            {"name": "S Chand Social Science Class 10", "baseUnit": "book", "bundleUnitName": "set", "bundleMultiplier": 1, "minStockAlert": 6},
        ],
        "Competitive Exam Books": [
            {"name": "NCERT Exemplar Class 10", "baseUnit": "book", "bundleUnitName": "set", "bundleMultiplier": 1, "minStockAlert": 5},
            {"name": "Arihant JEE Main Mathematics", "baseUnit": "book", "bundleUnitName": "set", "bundleMultiplier": 1, "minStockAlert": 4},
            {"name": "Arihant NEET Biology", "baseUnit": "book", "bundleUnitName": "set", "bundleMultiplier": 1, "minStockAlert": 4},
            {"name": "R.S. Aggarwal Verbal & Non-Verbal Reasoning", "baseUnit": "book", "bundleUnitName": "set", "bundleMultiplier": 1, "minStockAlert": 4},
            {"name": "Lucent's General Knowledge", "baseUnit": "book", "bundleUnitName": "set", "bundleMultiplier": 1, "minStockAlert": 5},
            {"name": "SSC CGL Previous Year Papers", "baseUnit": "book", "bundleUnitName": "set", "bundleMultiplier": 1, "minStockAlert": 4},
            {"name": "UPSC NCERT Polity Summary", "baseUnit": "book", "bundleUnitName": "set", "bundleMultiplier": 1, "minStockAlert": 3},
        ],
        "Copies & Notebooks": [
            {"name": "A4 Copy 200 Pages", "baseUnit": "copy", "bundleUnitName": "ream", "bundleMultiplier": 50, "minStockAlert": 100},
            {"name": "A4 Copy 100 Pages", "baseUnit": "copy", "bundleUnitName": "ream", "bundleMultiplier": 50, "minStockAlert": 100},
            {"name": "Big Size Register Copy 180 Pages", "baseUnit": "copy", "bundleUnitName": "bundle", "bundleMultiplier": 20, "minStockAlert": 40},
            {"name": "Small Size Copy 100 Pages", "baseUnit": "copy", "bundleUnitName": "bundle", "bundleMultiplier": 20, "minStockAlert": 60},
            {"name": "Plain Copy Unruled 100 Pages", "baseUnit": "copy", "bundleUnitName": "bundle", "bundleMultiplier": 20, "minStockAlert": 40},
            {"name": "Squared Math Copy 120 Pages", "baseUnit": "copy", "bundleUnitName": "bundle", "bundleMultiplier": 20, "minStockAlert": 40},
            {"name": "Spiral Notebook A4", "baseUnit": "copy", "bundleUnitName": "bundle", "bundleMultiplier": 10, "minStockAlert": 20},
        ],
        "Assignment Paper & Charts (Rolled)": [
            {"name": "Assignment Paper A4 (Rolled)", "baseUnit": "sheet", "bundleUnitName": "roll", "bundleMultiplier": 100, "minStockAlert": 200, "rolledState": "ROLLED"},
            {"name": "Assignment Paper A3 (Rolled)", "baseUnit": "sheet", "bundleUnitName": "roll", "bundleMultiplier": 100, "minStockAlert": 200, "rolledState": "ROLLED"},
            {"name": "Chart Paper White (Rolled)", "baseUnit": "sheet", "bundleUnitName": "roll", "bundleMultiplier": 20, "minStockAlert": 40, "rolledState": "ROLLED"},
            {"name": "Poster Paper Colour (Rolled)", "baseUnit": "sheet", "bundleUnitName": "roll", "bundleMultiplier": 10, "minStockAlert": 20, "rolledState": "ROLLED"},
            {"name": "Assignment Paper A4 (Unrolled Pack)", "baseUnit": "sheet", "bundleUnitName": "pack", "bundleMultiplier": 100, "minStockAlert": 200, "rolledState": "UNROLLED"},
        ],
        "Pens, Pencils & Desk Items": [
            {"name": "Blue Ball Pen (Box of 10)", "baseUnit": "pen", "bundleUnitName": "box", "bundleMultiplier": 10, "minStockAlert": 30},
            {"name": "Black Gel Pen (Box of 10)", "baseUnit": "pen", "bundleUnitName": "box", "bundleMultiplier": 10, "minStockAlert": 30},
            {"name": "HB Pencil (Box of 10)", "baseUnit": "pencil", "bundleUnitName": "box", "bundleMultiplier": 10, "minStockAlert": 30},
            {"name": "Eraser (Pack of 10)", "baseUnit": "piece", "bundleUnitName": "pack", "bundleMultiplier": 10, "minStockAlert": 20},
            {"name": "Sharpener (Pack of 10)", "baseUnit": "piece", "bundleUnitName": "pack", "bundleMultiplier": 10, "minStockAlert": 20},
            {"name": "Highlighter Set", "baseUnit": "set", "bundleUnitName": "pack", "bundleMultiplier": 5, "minStockAlert": 10},
            {"name": "A5 Daily Diary", "baseUnit": "piece", "bundleUnitName": "bundle", "bundleMultiplier": 10, "minStockAlert": 10},
            {"name": "Stapler with Staples", "baseUnit": "piece", "bundleUnitName": "box", "bundleMultiplier": 5, "minStockAlert": 5},
            {"name": "Geometry Box", "baseUnit": "set", "bundleUnitName": "box", "bundleMultiplier": 5, "minStockAlert": 10},
        ],
        "Blackboards & Whiteboards": [
            {"name": "Blackboard 2x3 ft", "baseUnit": "piece", "bundleUnitName": "set", "bundleMultiplier": 1, "minStockAlert": 2},
            {"name": "Blackboard 3x4 ft", "baseUnit": "piece", "bundleUnitName": "set", "bundleMultiplier": 1, "minStockAlert": 2},
            {"name": "Blackboard 4x6 ft", "baseUnit": "piece", "bundleUnitName": "set", "bundleMultiplier": 1, "minStockAlert": 1},
            {"name": "Whiteboard 2x3 ft", "baseUnit": "piece", "bundleUnitName": "set", "bundleMultiplier": 1, "minStockAlert": 2},
            {"name": "Whiteboard 3x4 ft", "baseUnit": "piece", "bundleUnitName": "set", "bundleMultiplier": 1, "minStockAlert": 2},
            {"name": "Whiteboard Marker Black", "baseUnit": "piece", "bundleUnitName": "box", "bundleMultiplier": 10, "minStockAlert": 10},
            {"name": "Whiteboard Duster", "baseUnit": "piece", "bundleUnitName": "pack", "bundleMultiplier": 5, "minStockAlert": 5},
        ],
        "Sports & School Gear": [
            {"name": "School Bag Standard", "baseUnit": "piece", "bundleUnitName": "carton", "bundleMultiplier": 10, "minStockAlert": 10},
            {"name": "Cricket Ball Leather", "baseUnit": "piece", "bundleUnitName": "box", "bundleMultiplier": 6, "minStockAlert": 6},
            {"name": "Football Size 5", "baseUnit": "piece", "bundleUnitName": "carton", "bundleMultiplier": 10, "minStockAlert": 5},
            {"name": "Skip Rope", "baseUnit": "piece", "bundleUnitName": "bundle", "bundleMultiplier": 10, "minStockAlert": 10},
        ],
    },
    "KIRANA": {
        "Staples & Grains": [
            {"name": "Atta 5 kg", "baseUnit": "bag", "bundleUnitName": "carton", "bundleMultiplier": 4, "minStockAlert": 8},
            {"name": "Rice 5 kg", "baseUnit": "bag", "bundleUnitName": "carton", "bundleMultiplier": 4, "minStockAlert": 8},
            {"name": "Toor Dal 1 kg", "baseUnit": "pack", "bundleUnitName": "carton", "bundleMultiplier": 10, "minStockAlert": 20},
            {"name": "Sugar 1 kg", "baseUnit": "pack", "bundleUnitName": "carton", "bundleMultiplier": 10, "minStockAlert": 20},
            {"name": "Salt 1 kg", "baseUnit": "pack", "bundleUnitName": "carton", "bundleMultiplier": 12, "minStockAlert": 24},
        ],
        "Edible Oils & Masala": [
            {"name": "Sunflower Oil 1 L", "baseUnit": "bottle", "bundleUnitName": "carton", "bundleMultiplier": 6, "minStockAlert": 12},
            {"name": "Mustard Oil 1 L", "baseUnit": "bottle", "bundleUnitName": "carton", "bundleMultiplier": 6, "minStockAlert": 12},
            {"name": "Turmeric Powder 100 g", "baseUnit": "pack", "bundleUnitName": "box", "bundleMultiplier": 12, "minStockAlert": 24},
            {"name": "Red Chilli Powder 100 g", "baseUnit": "pack", "bundleUnitName": "box", "bundleMultiplier": 12, "minStockAlert": 24},
            {"name": "Garam Masala 100 g", "baseUnit": "pack", "bundleUnitName": "box", "bundleMultiplier": 12, "minStockAlert": 24},
        ],
        "Biscuits, Snacks & Beverages": [
            {"name": "Tea Biscuit 200 g", "baseUnit": "pack", "bundleUnitName": "carton", "bundleMultiplier": 12, "minStockAlert": 24},
            {"name": "Instant Noodles Pack", "baseUnit": "pack", "bundleUnitName": "carton", "bundleMultiplier": 12, "minStockAlert": 24},
            {"name": "Tea Powder 250 g", "baseUnit": "pack", "bundleUnitName": "carton", "bundleMultiplier": 12, "minStockAlert": 24},
            {"name": "Coffee Powder 100 g", "baseUnit": "jar", "bundleUnitName": "carton", "bundleMultiplier": 6, "minStockAlert": 12},
        ],
        "Household & Personal Care": [
            {"name": "Bath Soap 100 g", "baseUnit": "piece", "bundleUnitName": "carton", "bundleMultiplier": 12, "minStockAlert": 24},
            {"name": "Detergent Powder 1 kg", "baseUnit": "pack", "bundleUnitName": "carton", "bundleMultiplier": 6, "minStockAlert": 12},
            {"name": "Toothpaste 100 g", "baseUnit": "tube", "bundleUnitName": "carton", "bundleMultiplier": 12, "minStockAlert": 24},
            {"name": "Matchbox", "baseUnit": "box", "bundleUnitName": "carton", "bundleMultiplier": 50, "minStockAlert": 50},
        ],
    },
    "ELECTRICAL": {
        "Wires & Cables": [
            {"name": "FR Copper Wire 1.5 sq mm (90 m)", "baseUnit": "roll", "bundleUnitName": "carton", "bundleMultiplier": 10, "minStockAlert": 10},
            {"name": "FR Copper Wire 2.5 sq mm (90 m)", "baseUnit": "roll", "bundleUnitName": "carton", "bundleMultiplier": 10, "minStockAlert": 10},
            {"name": "FR Copper Wire 4 sq mm (90 m)", "baseUnit": "roll", "bundleUnitName": "carton", "bundleMultiplier": 5, "minStockAlert": 5},
        ],
        "Switches & Sockets": [
            {"name": "Modular Switch 6A White", "baseUnit": "piece", "bundleUnitName": "box", "bundleMultiplier": 20, "minStockAlert": 40},
            {"name": "Modular Socket 6A White", "baseUnit": "piece", "bundleUnitName": "box", "bundleMultiplier": 20, "minStockAlert": 40},
            {"name": "Modular Switch 16A", "baseUnit": "piece", "bundleUnitName": "box", "bundleMultiplier": 10, "minStockAlert": 20},
            {"name": "Bell Push Switch", "baseUnit": "piece", "bundleUnitName": "box", "bundleMultiplier": 10, "minStockAlert": 10},
        ],
        "Lights & Fittings": [
            {"name": "LED Bulb 9W", "baseUnit": "piece", "bundleUnitName": "box", "bundleMultiplier": 10, "minStockAlert": 20},
            {"name": "LED Tube Light 18W", "baseUnit": "piece", "bundleUnitName": "carton", "bundleMultiplier": 10, "minStockAlert": 20},
            {"name": "LED Flood Light 50W", "baseUnit": "piece", "bundleUnitName": "carton", "bundleMultiplier": 4, "minStockAlert": 8},
            {"name": "Ceiling Fan 1200 mm", "baseUnit": "piece", "bundleUnitName": "carton", "bundleMultiplier": 1, "minStockAlert": 3},
        ],
        "Tools & Hardware": [
            {"name": "MCB 16A Single Pole", "baseUnit": "piece", "bundleUnitName": "box", "bundleMultiplier": 12, "minStockAlert": 12},
            {"name": "Insulation Tape", "baseUnit": "roll", "bundleUnitName": "box", "bundleMultiplier": 10, "minStockAlert": 20},
            {"name": "Screwdriver Set", "baseUnit": "set", "bundleUnitName": "box", "bundleMultiplier": 5, "minStockAlert": 5},
        ],
    },
    "SPORTS": {
        "Cricket": [
            {"name": "Cricket Bat English Willow", "baseUnit": "piece", "bundleUnitName": "carton", "bundleMultiplier": 4, "minStockAlert": 4},
            {"name": "Cricket Ball Leather", "baseUnit": "piece", "bundleUnitName": "box", "bundleMultiplier": 6, "minStockAlert": 12},
            {"name": "Batting Gloves", "baseUnit": "pair", "bundleUnitName": "carton", "bundleMultiplier": 6, "minStockAlert": 6},
            {"name": "Cricket Pads", "baseUnit": "pair", "bundleUnitName": "carton", "bundleMultiplier": 4, "minStockAlert": 4},
        ],
        "Football & Volleyball": [
            {"name": "Football Size 5", "baseUnit": "piece", "bundleUnitName": "carton", "bundleMultiplier": 10, "minStockAlert": 10},
            {"name": "Volleyball Size 4", "baseUnit": "piece", "bundleUnitName": "carton", "bundleMultiplier": 10, "minStockAlert": 10},
            {"name": "Goalkeeper Gloves", "baseUnit": "pair", "bundleUnitName": "box", "bundleMultiplier": 6, "minStockAlert": 6},
        ],
        "Fitness & Accessories": [
            {"name": "Skipping Rope", "baseUnit": "piece", "bundleUnitName": "bundle", "bundleMultiplier": 10, "minStockAlert": 10},
            {"name": "Yoga Mat", "baseUnit": "piece", "bundleUnitName": "carton", "bundleMultiplier": 5, "minStockAlert": 5},
            {"name": "Dumbbell Pair 5 kg", "baseUnit": "pair", "bundleUnitName": "carton", "bundleMultiplier": 2, "minStockAlert": 4},
            {"name": "Water Bottle 1 L", "baseUnit": "piece", "bundleUnitName": "carton", "bundleMultiplier": 12, "minStockAlert": 12},
        ],
    },
    "CUSTOM": {
        "Cyber Cafe Essentials": [
            {"name": "Printing Paper A4 70 GSM (Ream)", "baseUnit": "ream", "bundleUnitName": "carton", "bundleMultiplier": 5, "minStockAlert": 5},
            {"name": "Ink Cartridge Black", "baseUnit": "piece", "bundleUnitName": "box", "bundleMultiplier": 5, "minStockAlert": 5},
            {"name": "Laminating Pouch A4", "baseUnit": "pack", "bundleUnitName": "box", "bundleMultiplier": 10, "minStockAlert": 10},
            {"name": "USB Cable Type A to B", "baseUnit": "piece", "bundleUnitName": "box", "bundleMultiplier": 10, "minStockAlert": 10},
            {"name": "Blank CD/DVD", "baseUnit": "piece", "bundleUnitName": "spindle", "bundleMultiplier": 50, "minStockAlert": 50},
        ],
        "General Counter Items": [
            {"name": "Counter Receipt Roll", "baseUnit": "roll", "bundleUnitName": "box", "bundleMultiplier": 10, "minStockAlert": 10},
            {"name": "Pen (Blue)", "baseUnit": "piece", "bundleUnitName": "box", "bundleMultiplier": 10, "minStockAlert": 20},
        ],
    },
}


def main() -> int:
    out_dir = Path(__file__).resolve().parent.parent / "app/src/main/assets/catalogs"
    out_dir.mkdir(parents=True, exist_ok=True)
    total = 0
    for shop_type, categories in CATALOGS.items():
        catalog = {
            "shopType": shop_type,
            "categories": [
                {"name": cat_name, "items": [
                    {
                        "name": item["name"],
                        "baseUnit": item["baseUnit"],
                        "bundleUnitName": item["bundleUnitName"],
                        "bundleMultiplier": item["bundleMultiplier"],
                        "minStockAlert": item["minStockAlert"],
                        "rolledState": item.get("rolledState", "NONE"),
                    }
                    for item in items
                ]}
                for cat_name, items in categories.items()
            ],
        }
        (out_dir / f"{shop_type.lower()}.json").write_text(
            json.dumps(catalog, indent=2, ensure_ascii=False) + "\n", encoding="utf-8"
        )
        with (out_dir / f"{shop_type.lower()}.csv").open("w", newline="", encoding="utf-8") as handle:
            writer = csv.writer(handle)
            writer.writerow(["shop_type", "category", "item", "base_unit", "bundle_unit",
                             "bundle_multiplier", "min_stock_alert", "rolled_state"])
            for cat in catalog["categories"]:
                for item in cat["items"]:
                    writer.writerow([shop_type, cat["name"], item["name"], item["baseUnit"],
                                     item["bundleUnitName"], item["bundleMultiplier"],
                                     item["minStockAlert"], item["rolledState"]])
                    total += 1
    print(f"Generated {len(CATALOGS)} shop packs ({total} items) in {out_dir}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
