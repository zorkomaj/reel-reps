# Exercise source

`free-exercise-db.json` is the exercise list the app's library is built from, kept exactly as downloaded.

- Source: https://raw.githubusercontent.com/yuhonas/free-exercise-db/main/dist/exercises.json
- Fetched: 2026-12-24
- Licence of the data: The Unlicense

## Licence wording

From the repository's `README.md`:

> * **Exercise Data (JSON):** Released into the public domain under [The Unlicense](LICENSE), adapted and re-worked from the upstream project [wrkout/exercises.json](https://github.com/wrkout/exercises.json).
> * **Exercise Images:** These images were originally sourced from an upstream project Do not assume they are public domain; review copyright ownership before using them in commercial or public-facing projects, for more context or to contribute see the open issue at https://github.com/yuhonas/free-exercise-db/issues/13

The images are not covered by that licence. None are downloaded or bundled: the generated library drops the `images` field.

The repository's `LICENSE`, in full:

```
This is free and unencumbered software released into the public domain.

Anyone is free to copy, modify, publish, use, compile, sell, or
distribute this software, either in source code form or as a compiled
binary, for any purpose, commercial or non-commercial, and by any
means.

In jurisdictions that recognize copyright laws, the author or authors
of this software dedicate any and all copyright interest in the
software to the public domain. We make this dedication for the benefit
of the public at large and to the detriment of our heirs and
successors. We intend this dedication to be an overt act of
relinquishment in perpetuity of all present and future rights to this
software under copyright law.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND,
EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF
MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT.
IN NO EVENT SHALL THE AUTHORS BE LIABLE FOR ANY CLAIM, DAMAGES OR
OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE,
ARISING FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR
OTHER DEALINGS IN THE SOFTWARE.

For more information, please refer to <https://unlicense.org>
```

## The other files here

- `extras.json`: exercises the source lacks, written for this app, in the format of the generated library. Their ids start with `rr_`.
- `kind-overrides.json`: source id to the way its sets are counted, for exercises the name and equipment rule gets wrong.
- `name-overrides.json`: source id to the name shown in the app, for exercises whose source name is not what a gym calls them.

## Rebuilding the library

`gradlew :core:generateExerciseLibrary` writes `app/src/main/assets/exercises.json`. Do not edit that file by hand.
`app/src/main/assets/hevy_aliases.json` is written by hand. No two titles in it may share an id.
