#!/usr/bin/env bash
# Runs the render check of the camouflage (task 22.2) on nodes and compares the screenshots:
#   scripts/rendercheck_camouflage.sh 1.21.1-neoforge [26.3-fabric ...]
# The check starts a Minecraft client on this desktop (muted), builds the scene of
# contrib/rendercheck/camouflage.txt and quits. Exit code 0: on every node the camouflaged wall looks like the
# real wall.
set -u
cd "$(dirname "$0")/.."
mkdir -p build
failed=0
for node in "$@"; do
    loader="${node##*-}"
    version="${node%-*}"
    suffix=""
    if [ "$version" != "1.21.1" ]; then
        suffix="-$version"
    fi
    shots="run/${loader}-rendercheck${suffix}/screenshots"
    rm -f "$shots"/camouflage-*.png
    echo "== $node"
    ./gradlew ":${node}:runRenderCheck" --console=plain -q >"build/rendercheck-${node}.log" 2>&1
    echo "gradle exit code $? (log: build/rendercheck-${node}.log)"
    echo "Noise (the real wall twice):"
    python -W ignore scripts/compare_screenshots.py "$shots/camouflage-real.png" "$shots/camouflage-real-again.png"
    echo "Real wall against camouflaged wall:"
    python -W ignore scripts/compare_screenshots.py "$shots/camouflage-real.png" \
        "$shots/camouflage-camouflaged.png" --diff "build/rendercheck-${node}-diff.png" || failed=1
done
exit $failed
