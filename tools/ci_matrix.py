"""Emit CI matrix outputs (nodes, uploads, jars) for .github/workflows/ci.yml.

Each line has the form `name=json`.
  nodes    build jobs per node (mc, java, gradle_java, targets, cache)
  uploads  Release upload jobs per jar (mc, loader, modrinth_loaders, game_versions, java)
  jars     total release jar count
"""

import argparse
import json

from tools import project
from tools.project import Node, Target


def row(node: Node) -> dict:
    return {
        "mc": node.minecraft,
        "java": node.java,
        "gradle_java": node.gradle_java,
        "targets": " ".join(target.name for target in node.targets),
        # All modern Gradle caches combined exceed GitHub's repository cache limit, so only legacy writes cache.
        "cache": node.legacy,
    }


def upload(target: Target, properties: dict[str, str]) -> dict:
    versions = properties.get("modrinth_versions", target.minecraft)
    loaders = target.loader
    if target.loader == "fabric":
        versions = properties.get("modrinth_versions_fabric", versions)
        loaders = properties.get("modrinth_loaders_fabric", loaders)
    return {
        "mc": target.minecraft,
        "loader": target.loader,
        "modrinth_loaders": " ".join(loaders.split()),
        "game_versions": " ".join(versions.split()),
        "java": str(target.java),
    }


def outputs(nodes: tuple[Node, ...]) -> dict[str, object]:
    uploads = [upload(target, node.properties()) for node in nodes for target in node.targets]
    return {"nodes": [row(node) for node in nodes], "uploads": uploads, "jars": len(uploads)}


def main(arguments: list[str]) -> int:
    parser = argparse.ArgumentParser(prog="python -m tools ci-matrix", description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.parse_args(arguments)
    for name, value in outputs(project.nodes()).items():
        print(f"{name}={json.dumps(value, separators=(',', ':'))}")
    return 0
