"""Check that the command files in .apm/prompts match the command skills.

Every command skill carries `argument-hint`, and every command file is generated
from it: APM deploys the files as native slash commands, and the file loads the
skill of the same name. This check keeps the two sides in sync without a running
TDM3: each command file names an existing command skill, the `argument-hint` of
the file matches the one of the skill, and the metadata that keeps the agents
from auto-invoking a command is in place. The checks run both ways, so a command
skill without a file, or a file without a skill, fails.

  python tests/check_prompts.py

The exit code is 0 when every check passes and 1 otherwise. Python 3.9+,
standard library only.
"""

from pathlib import Path

BASE = Path(__file__).resolve().parents[1]
SKILLS = BASE / ".apm" / "skills"
PROMPTS = BASE / ".apm" / "prompts"
PREFIX = "tdm-"

results: list[tuple[str, bool]] = []


def check(label, condition, detail=""):
    """Record and print one check."""
    results.append((label, bool(condition)))
    mark = "PASS  " if condition else "FAIL  "
    print(mark + label + ("" if condition else f"   {detail}"))


def frontmatter(path):
    """Return the frontmatter of a markdown file as a flat dict.

    Reads the `---` block of a SKILL.md or of a prompt file, and flattens every
    `key: value` line into a top-level entry, so `metadata:` with
    `opencode/autoinvoke:` below it becomes the key `opencode/autoinvoke`.
    Comment lines are skipped. Returns None without frontmatter.
    """
    lines = path.read_text(encoding="utf-8").splitlines()
    if not lines or lines[0].strip() != "---":
        return None
    flat = {}
    for line in lines[1:]:
        if line.strip() == "---":
            return flat
        if ":" not in line or line.lstrip().startswith("#"):
            continue
        key, _, value = line.strip().partition(":")
        flat[key.strip()] = value.strip().strip('"')
    return flat


def body_after_frontmatter(path):
    """Return the text of a markdown file after the closing `---`."""
    lines = path.read_text(encoding="utf-8").splitlines()
    tail = lines[1:]
    for position, line in enumerate(tail, start=1):
        if line.strip() == "---":
            return "\n".join(lines[position:])
    return ""


def command_skills():
    """Return the command skills as a dict and the folders of the nameless ones.

    A command skill carries `disable-model-invocation: true` and an
    `argument-hint`. Support skills such as tdm-common carry
    `disable-model-invocation: true` too, but no `argument-hint`, and are not
    commands. The dict is {name: frontmatter}; a skill whose frontmatter has no
    `name` cannot be keyed, and lands in the second list for main to report.
    """
    out = {}
    unnamed = []
    for folder in sorted(SKILLS.iterdir()):
        meta = frontmatter(folder / "SKILL.md") if (folder / "SKILL.md").exists() else None
        if not meta or "argument-hint" not in meta:
            continue
        if meta.get("disable-model-invocation") != "true":
            continue
        if meta.get("name"):
            out[meta["name"]] = meta
        else:
            unnamed.append(folder.name)
    return out, unnamed


def command_files():
    """Return the command files: {name: (frontmatter, body)}."""
    out = {}
    for file in sorted(PROMPTS.glob("*.prompt.md")):
        out[file.name[: -len(".prompt.md")]] = (
            frontmatter(file),
            body_after_frontmatter(file),
        )
    return out


def policy(path):
    """Return the policy of an `agents/openai.yaml` file as a flat dict, or None.

    Comment lines are skipped: a comment holding a colon would otherwise become
    an entry and masquerade as policy content in a failure detail.
    """
    if not path.exists():
        return None
    flat = {}
    for line in path.read_text(encoding="utf-8").splitlines():
        if ":" not in line or line.lstrip().startswith("#"):
            continue
        key, _, value = line.strip().partition(":")
        flat[key.strip()] = value.strip().strip('"')
    return flat


def main():
    """Run all checks and return the exit code."""
    skills, unnamed = command_skills()
    files = command_files()

    check(
        "the package ships command files and command skills",
        bool(skills) and bool(files),
        f"{len(files)} command files, {len(skills)} command skills",
    )
    check("every command skill has a name", not unnamed, str(unnamed))
    orphans = sorted(set(files) - set(skills))
    check("every command file names an existing command skill", not orphans, str(orphans))
    missing = sorted(set(skills) - set(files))
    check("every command skill has a command file", not missing, str(missing))
    check("command names carry the tdm- prefix", all(n.startswith(PREFIX) for n in files))

    for name in sorted(set(files) & set(skills)):
        meta, body = files[name]
        skill = skills[name]
        check(
            f"{name}: the argument hint of the file matches the one of the skill",
            meta and meta.get("argument-hint") == skill["argument-hint"],
            f"file={meta and meta.get('argument-hint')!r} skill={skill['argument-hint']!r}",
        )
        check(
            f"{name}: the file describes what the command does",
            bool(meta and meta.get("description")),
        )
        parts = (
            (f"the mention of the `{name}` skill", f"`{name}` skill" in body),
            ("$ARGUMENTS", "$ARGUMENTS" in body),
        )
        check(
            f"{name}: the file loads the skill and passes the arguments",
            all(ok for _, ok in parts),
            ", ".join(label for label, ok in parts if not ok),
        )
        check(
            f"{name}: OpenCode does not auto-invoke the skill",
            skill.get("opencode/autoinvoke") == "false",
            str(skill.get("opencode/autoinvoke")),
        )
        codex = policy(SKILLS / name / "agents" / "openai.yaml")
        check(
            f"{name}: Codex does not implicitly invoke the skill",
            codex is not None and codex.get("allow_implicit_invocation") == "false",
            str(codex),
        )

    failed = [label for label, ok in results if not ok]
    print(f"\n{len(results) - len(failed)} of {len(results)} checks passed")
    for label in failed:
        print(f"  FAILED: {label}")
    return 1 if failed else 0


if __name__ == "__main__":
    sys_exit = main()
    raise SystemExit(sys_exit)
