#!/usr/bin/env python3
"""Compares two screenshots of the render check (contrib/rendercheck, task 22.2).

    python scripts/compare_screenshots.py <expected.png> <actual.png> [--diff <diff.png>] [--tolerance <0-255>]

Prints how many pixels differ by more than the tolerance in a color channel, the largest difference and the box
around the differing pixels, and exits with 1 if any pixel differs. With --diff, an image of the differences is
written: the differing pixels in red over the darkened expected image.
"""

import argparse
import sys

from PIL import Image, ImageChops


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("expected")
    parser.add_argument("actual")
    parser.add_argument("--diff", help="write an image of the differences to this file")
    parser.add_argument("--tolerance", type=int, default=2, help="largest accepted difference of a channel")
    arguments = parser.parse_args()

    expected = Image.open(arguments.expected).convert("RGB")
    actual = Image.open(arguments.actual).convert("RGB")
    if expected.size != actual.size:
        print(f"The sizes differ: {expected.size} and {actual.size}")
        return 1
    difference = ImageChops.difference(expected, actual)
    # The largest difference of the three channels of each pixel
    red, green, blue = difference.split()
    largest = ImageChops.lighter(ImageChops.lighter(red, green), blue)
    mask = largest.point(lambda value: 255 if value > arguments.tolerance else 0)
    differing = sum(1 for value in mask.getdata() if value)
    total = expected.size[0] * expected.size[1]
    print(f"{differing} of {total} pixels differ by more than {arguments.tolerance}; "
          f"largest difference {largest.getextrema()[1]}; box {mask.getbbox()}")
    if arguments.diff:
        dark = expected.point(lambda value: value // 3)
        dark.paste((255, 0, 0), mask=mask)
        dark.save(arguments.diff)
    return 1 if differing else 0


if __name__ == "__main__":
    sys.exit(main())
