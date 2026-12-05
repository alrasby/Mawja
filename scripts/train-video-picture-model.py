#!/usr/bin/env python3
"""Generate nearest-centroid profiles from synthetic luminance distortions."""
import random
import statistics

randomizer = random.Random(20261205)
profiles = ("original", "low_exposure", "low_contrast")
frames = {profile: [] for profile in profiles}
for _ in range(600):
    mean = randomizer.uniform(.40, .61)
    spread = randomizer.uniform(.16, .27)
    reference = [max(0, min(1, randomizer.gauss(mean, spread))) for _ in range(512)]
    exposure = randomizer.uniform(.35, .68)
    contrast = randomizer.uniform(.24, .55)
    variants = (
        reference,
        [value * exposure for value in reference],
        [.5 + (value - .5) * contrast for value in reference],
    )
    for profile, pixels in zip(profiles, variants):
        frames[profile].append((statistics.mean(pixels), statistics.pstdev(pixels)))

for profile in profiles:
    centroid = [statistics.mean(values) for values in zip(*frames[profile])]
    print(f"{profile}: " + ", ".join(f"{value:.6f}" for value in centroid))
