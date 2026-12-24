# The program runner

The program runner runs c0de programs without Minecraft. It reads a program in the text notation of the guide ("Reading the examples"), validates it, runs one of its functions and prints what happened. The website c0de.at uses it to test the programs of its tutorials against every release of c0de, so a change of the language that breaks a tutorial is found before the tutorial is out of date.

Every release attaches it to the GitHub release as `c0de-runner-<version>.jar`. It needs Java 21 or newer. Build it yourself with `./gradlew :core:runnerJar` (in `core/build/runner/`).

## Usage

```
java -jar c0de-runner-<version>.jar [--options options.yaml] [--expected expected.yaml] program.c0de
```

| Exit code | Meaning |
|---|---|
| 0 | The program is valid and ran to its end, and it matches the expected values |
| 1 | The program is invalid, didn't end, crashed (without `--expected`) or doesn't match the expected values |
| 2 | Wrong command line, or a file can't be read |

`--version` prints the version of the runner, which is also the value of `C0DE_VERSION` in the programs it runs.

## The program

The file contains the program as the guide writes it: one line of text per line of the sheet, four spaces per block of indentation, keywords in capitals, names, literals and operators in between.

```c0de
PROGRAM doubler
NOOP
NOOP
FUNCTION twice
    PARAMETER n INTEGER
    RESULT result INTEGER
BEGIN
    ASSIGN result n * 2 ;
END FUNCTION
```

The library c0de/minecraft needs the game. The runner knows its struct types and its functions with their parameters and results, so it validates programs that include it like the game does, and runs them until they call one of its functions: that call raises INVALID_ARGUMENT with a message that says the function needs the game. Functions that don't call the library, e.g. one that computes a POSITION, can be run and tested.

## Options

The options file is YAML. Every key is optional.

```yaml
function: twice               # the entry function (main)
parameters:                   # the values of its parameters, as FROM_YAML reads them
  n: 10
input: [Steve, 21]            # the values for INPUT, in the order the program asks for them
keys: "yn"                    # the keys for INKEY, one character each
seed: 0                       # the seed of RANDOM (0)
time: 2026-01-01T12:00:00Z    # the clock, which stands still (2026-01-01T12:00:00Z)
zone: UTC                     # the time zone (UTC)
columns: 48                   # the size of the screen for PRINT (48 x 20, like a laptop)
rows: 20
max_steps: 1000000            # the program is stopped after this many steps (1000000)
vault:                        # the vault of the player who starts the program (none)
  secrets:                    # the secrets in the vault, with type and value
    apiKey: {type: STRING, value: abc}
  persistent:                 # the persistent vault (none)
    password: secret          # the password that opens it
    open: false               # true if it is open already (false)
    secrets:                  # the secrets in its file: in the vault from the start if open is true, else added by OPEN_VAULT
      token: {type: STRING, value: xyz}
```

Parameters without a value in the file need a default value in the program. A program that waits for more INPUT than the file has is stopped.

Without `vault`, the program has no vault: SECRET and the functions of c0de/security raise VAULT_UNAVAILABLE. With it, they work on the vault of the file in memory; CREATE_VAULT and OPEN_VAULT need a password, as there is nobody to ask (VAULT_CANCELLED without one). The runner never reads or writes KeePass files. Sensitive values that WRITE puts into items appear as `***` in `written` (see [Security](concept/20-lib-security.md)).

The values of `parameters` and `input` are YAML values, converted to the type of the parameter or of the variable of INPUT like FROM_YAML does: numbers, strings and `true`/`false` as they are, arrays as lists and hashes and structs as maps, e.g. `{x: 1, y: 64, z: 2}` for a POSITION. (A laptop reads what the player types as JSON instead.) The values of `input` don't appear in `screen`: the runner shows only what the program prints.

## The report

The runner prints a report as YAML:

```yaml
program: doubler
function: twice
valid: true
problems: []                  # line, code and message of every problem, each once and sorted by line; also lines wider than a sheet (x=28)
run: true                     # false if the program is invalid and was only validated
state: FINISHED               # FINISHED, CRASHED or STOPPED
steps: 3
exit_code: 0
results:
  result: 20
screen: []                    # the rows of the screen, without empty rows at the end
written: []                   # the values of WRITE, as name: value
```

A crashed program has an `error` with `code`, `name`, `message`, `context` and `line`; a stopped one says why in `stopped`. The `name` is that of the error of the language, e.g. DIVISION_BY_ZERO. An error of a library (codes from 1000 on) has the name of the INTEGER constant with its code in the first library the program includes that has one, e.g. CANVAS_LIMIT for 1100 in a program that includes c0de_paint/cpaint (since 0.7.3). Other codes, like those a program raises itself with RAISE, have no `name`.

## Expected values

With `--expected`, the runner compares the report with a YAML file that contains the parts of the report that matter. Every key of the file must be in the report with the same value; maps may have more keys in the report, lists must be equal.

```yaml
results:
  result: 20
```

A program that crashes on purpose can expect its error:

```yaml
state: CRASHED
error:
  name: DIVISION_BY_ZERO
  line: 9
```

## The layout of a program

`--layout` prints the blocks of the program as they lie on the sheet, instead of running it. The website uses it with the 3D models of the blocks (`c0de-models-<version>.zip`, made by `scripts/export_models.py`) to show programs in 3D.

```
java -jar c0de-runner-<version>.jar --layout program.c0de
```

```yaml
program: doubler
lines:
- z: 0                        # the line, counted from the north end of the sheet
  state: valid                # the color of the line number: valid, incomplete, invalid or neutral (NOOP, COMMENT)
  blocks:
  - x: 5                      # the relative x coordinate on the sheet (5 to 28)
    block: c0de:program_block # the ID of the block, a key of "blocks" in index.json of the models
    text: PROGRAM             # the block in the notation
  - x: 6
    block: c0de:label_block
    text: doubler
```

Operators also have the `state` of their block (e.g. `operator=add`), which selects their model.

## Libraries of other mods

A mod can bring its libraries and built-in constants to the runner with a jar of its own that implements `de.joernott.c0de.core.library.LibraryProvider` and names it in `META-INF/services/de.joernott.c0de.core.library.LibraryProvider`. Put it on the class path next to the runner:

```
java -cp c0de-runner-<version>.jar:c0de-net-runner-<version>.jar de.joernott.c0de.core.runner.Main program.c0de
```

(on Windows, separate the jars with `;`).
