# Null safety

Whole repository. A value that may be absent (`null`, `undefined`, `None`) is dereferenced only
after the code has dealt with the absence, and the build proves it: a possible dereference of an
absent value fails the build, not a run in production. Each part has its tool; the tools for the
backend and the frontend are added by the later plans of issue #352.

| Part | Tool | Status |
|---|---|---|
| ta-runner | basedpyright, `standard` mode | checked, see below |

## ta-runner

- **Tool**: [basedpyright](https://docs.basedpyright.com/), a dev dependency of `artifact/ta-runner`.
- **Mode**: `typeCheckingMode = "standard"`, over `ta_runner` and `tests`, configured in
  `[tool.basedpyright]` of `artifact/ta-runner/pyproject.toml`.
- **Where it runs**: `mise run runner-test` (so CI's *ta-runner* job) and the ta-runner step of
  `mise run check`. Not in the pre-commit hook. Locally: `cd artifact/ta-runner && uv run basedpyright`.
- **What it finds**: a possible `None` dereference, a wrong argument or return type, an attribute
  that does not exist, a protocol an implementation does not satisfy.

Why this tool and mode:

- It infers the return types of TradingAgents from its source, so `ta_runner/engine/compat.py` is
  checked against upstream without stubs. mypy treats the untyped upstream as `Any` and checks
  nothing at that boundary; ty missed a possible `None` key in `callbacks.py` and an untyped
  upstream value in `compat.py`.
- `strict` (and basedpyright's own default) report hundreds of "unknown type" findings that come
  from the untyped upstream and unannotated tests, not from a defect. Revisit once TradingAgents
  ships type information.
- It needs no Node.js setup and runs in about two seconds.

How to fix a finding:

- Narrow the value (`if x is None: ...`, an early return or raise), or change the type to say it
  is never absent. Do not silence it with `cast` or `# type: ignore`.
- `spec.json` is read with explicit checks in `ta_runner/protocol/spec.py` that raise a
  `SpecError` for a missing or mistyped field; there is no schema library.
