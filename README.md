# External Sort Engine

Sort a UTF-8 text file even when keeping every line in memory is undesirable. The engine builds sorted runs on disk and merges them in groups with a priority queue.

## What happens on disk

```text
input          sorted runs          merge passes
b a c d a e    [a b] [c d] [a e]    [a b c d] [a e]
                                            |
                                            v
                                      [a a b c d e]
```

The run size controls the maximum number of lines sorted at once. The fan-in controls the number of input readers in one merge and the size of the heap. With fan-in 3, the engine opens no more than three input runs at once.

The final run is moved into the destination path atomically, on a filesystem supporting that operation. Temporary files live next to the destination and are cleaned up after the operation. It can also sort in place because the initial reader closes before the final replacement.

## Reproduce a multi-pass sort

```bash
java -cp build ExternalSort input.txt output.txt 1000 8
```

For the example test fixture, the parameters are 13 lines per run and fan-in 3.

| Metric | Actual result |
|:--|--:|
| Input lines | 1,006 |
| Initial runs | 78 |
| Merge passes | 4 |

The test compares all output lines with Java's in-memory sort, checks duplicate and empty lines, and exercises in-place sorting and empty input.

## Operational details

Each merge pass makes a sequential read and write over participating runs. Sorting costs roughly O(N log R) comparisons for the initial runs of size R and O(N log F) per merge pass with fan-in F. The input stream and heap do not grow with total line count, but the run manifest stores one path per temporary run.

Memory is bounded by line counts rather than bytes. A single very long line can still use substantial memory. Java's lexicographic UTF-16 comparison is used, not locale-aware collation or numeric comparison. Newlines are normalised to the platform separator. If an atomic move is unsupported, the operation fails instead of silently falling back to a non-atomic replacement. The engine does not fsync files or recover interrupted sorts.

## Build and test

Requires a JDK 17 or later. There are no external dependencies.

```bash
mkdir -p build
javac --release 17 -d build src/main/java/*.java src/test/java/*.java
java -cp build ExternalSortTest
```

Provide input/output paths to the CLI as shown above.

Tested locally using OpenJDK 21 with Java 17 source/target settings.
