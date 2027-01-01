# Null safety

Whole repository. A value that may be absent (`null`, `undefined`, `None`) is dereferenced only
after the code has dealt with the absence, and the build proves it: a possible dereference of an
absent value fails the build, not a run in production. Each part has its tool; the tools for the
backend and the frontend are added by the later plans of issue #352.

| Part | Tool | Status |
|---|---|---|
| ta-runner | basedpyright, `standard` mode | checked, see below |
| Frontend and e2e | `noUncheckedIndexedAccess`, two typescript-eslint rules | checked, see [below](#frontend-and-e2e) |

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

## Frontend and e2e

`strict` alone lets `list[0].x` and `value!` through. Three settings close that:

- **`noUncheckedIndexedAccess`** in `artifact/frontend/tsconfig.json`, `tsconfig.node.json` and
  `e2e/tsconfig.json`: reading an array element or a record entry gives `T | undefined`. Checked by
  `vue-tsc` and `tsc` (`pnpm run type-check`, part of the frontend build).
- **`@typescript-eslint/no-non-null-assertion`**: a `!` is an error.
- **`@typescript-eslint/no-unnecessary-condition`**: a `?.`, `??` or `if` on a value the type says
  is never null is an error.

The two rules are in the `app/null-safety` block of `artifact/frontend/eslint.config.js`, for
`src/**/*.{ts,vue}` except `*.spec.ts`; they run in `pnpm lint` (`mise run check`, CI). They need
type information: `@vue/eslint-config-typescript` turns on the TypeScript project service for
`.ts` and `.vue` files as soon as a typed rule is configured. Lint takes about 7 s instead of 2 s.

`!` stays allowed in specs and in e2e: a wrong one fails the test, which is what a test is for.

How to fix a finding:

- Narrow the value: `if`, `?.`, `??`, or iterate instead of indexing (`for...of`, `flatMap`,
  `.at(-1)` into a local that is checked). An `eslint-disable` needs a reason.
- A condition reported as unnecessary is removed only when the backend cannot send null there.
  Otherwise the type in `shared/api/types.ts` is wrong: list the field as nullable in `Present`
  (as `owner` of `Analysis` and `Preset`).

Options turned down, measured on the code when they were considered:

- `@typescript-eslint/no-unsafe-*`: ESLint cannot resolve `.vue` imports in `.ts` files, so the rules
  report correct code (`app/main.ts`); `@vue/eslint-config-typescript` switches them off for the
  same reason.
- `strict-boolean-expressions`: a style rule here; the compiler already checks the dereference.
- `exactOptionalPropertyTypes`: 22 findings, mostly props of Naive UI; it clashes with library types.
- A typed preset (`recommendedTypeChecked`): it brings unrelated rules (`unbound-method`,
  `require-await`, ...); only the two rules are added.
- Run-time validation of API responses (zod, valibot): the UI and the backend ship in one jar and the
  API types are generated from the backend's OpenAPI.

Which API fields may be null is still listed by hand in `shared/api/types.ts`.
