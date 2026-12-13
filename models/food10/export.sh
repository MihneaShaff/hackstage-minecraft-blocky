#!/bin/bash
# Run at repo root on the host. The generator and tests need no Bukkit classpath.
set -eu
source_dir=plugins/nibiru-core/plugin/src/main/java/ro/nibiru/core/gen
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -d "$out" "$source_dir/Canvas.java" "$source_dir"/resort/food/*.java
mkdir -p layouts
java -cp "$out" ro.nibiru.core.gen.resort.food.FoodBoulevard layouts/food.json "$out/blocks"
python3 models/food10/check.py "$out/blocks"
python3 models/food10/preview.py "$out/blocks"
