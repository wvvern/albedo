"""Emit CI matrix outputs for .github/workflows/ci.yml.

Each line has the form `name=value`.
  nodes        JSON build jobs per node (mc, java, gradle_java, targets, cache)
  uploads      JSON release upload jobs per jar (mc, loader, modrinth_loaders, game_versions, java)
  jars         total release jar count
  mod_version  mod version from the tag (empty when no tag is given)
  scoped       true for compatibility tags (vX.Y.Z+mc<node>[+<node>...]), else false
  scope_label  comma-separated node names for scoped tags, empty otherwise
"""

import argparse
import json
import re

from tools import project
from tools.project import Node, Target
from tools.report import ToolError

TAG_PATTERN = re.compile(r"^v(?P<version>[0-9A-Za-z._-]+)(?:\+mc(?P<nodes>[0-9A-Za-z._-]+(?:\+[0-9A-Za-z._-]+)*))?$")


def parse_tag(tag: str) -> tuple[str, tuple[str, ...]]:
    """Parse a release tag into `(mod_version, scoped_node_names)`."""
    if not tag:
        return "", ()
    match = TAG_PATTERN.fullmatch(tag)
    if not match:
        raise ToolError(f"unsupported release tag {tag!r}; expected vX.Y.Z or vX.Y.Z+mc<node>[+<node>...]")
    raw_nodes = match["nodes"]
    if not raw_nodes:
        return match["version"], ()
    names = tuple(raw_nodes.split("+"))
    if len(set(names)) != len(names):
        raise ToolError(f"duplicate node in release tag {tag!r}")
    return match["version"], names


def select_nodes(nodes: tuple[Node, ...], wanted: tuple[str, ...]) -> tuple[Node, ...]:
    if not wanted:
        return nodes
    by_name = {node.name: node for node in nodes}
    unknown = [name for name in wanted if name not in by_name]
    if unknown:
        raise ToolError(f"unknown node(s) in release tag: {' '.join(unknown)}")
    wanted_set = set(wanted)
    return tuple(node for node in nodes if node.name in wanted_set)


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


def outputs(nodes: tuple[Node, ...], tag: str = "") -> dict[str, object]:
    mod_version, wanted = parse_tag(tag)
    selected = select_nodes(nodes, wanted)
    uploads = [upload(target, node.properties()) for node in selected for target in node.targets]
    scoped = bool(wanted)
    return {
        "nodes": [row(node) for node in selected],
        "uploads": uploads,
        "jars": len(uploads),
        "mod_version": mod_version,
        "scoped": scoped,
        "scope_label": ", ".join(node.name for node in selected) if scoped else "",
    }


def format_output(value: object) -> str:
    return value if isinstance(value, str) else json.dumps(value, separators=(",", ":"))


def main(arguments: list[str]) -> int:
    parser = argparse.ArgumentParser(prog="python -m tools ci-matrix", description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--tag", default="", help="release tag (e.g. v1.2.0 or v1.2.0+mc26.4)")
    tag = parser.parse_args(arguments).tag
    for name, value in outputs(project.nodes(), tag).items():
        print(f"{name}={format_output(value)}")
    return 0
