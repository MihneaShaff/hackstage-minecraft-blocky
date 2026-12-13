#!/bin/bash
# From the repository root, tools/rt sh 'bash models/rides/sample.sh'
set -eu
core=plugins/nibiru-core/plugin/src/main/java
rides=plugins/nibiru-events/plugin/src/main/java/ro/nibiru/events/rides
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
javac -sourcepath "$core" -d "$tmp" models/rides/{SwapLists,TrackPoints}.java "$rides"/{RideMath,CoasterTrack}.java
cd models/rides
java -cp "$tmp" ro.nibiru.core.gen.zones.SwapLists
java -cp "$tmp" ro.nibiru.events.rides.TrackPoints > track.txt
