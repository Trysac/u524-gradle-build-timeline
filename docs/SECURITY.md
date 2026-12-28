# Security notes

## Threat model

`io.github.trysac:gradle-build-timeline` reads one timeline file, writes one HTML file, and provides an init script that the user runs in their own build.

Defended:

- **Hostile timeline content**: task names, warnings and the title are HTML-escaped (`&`, `<`, `>`, `"`, `'`) before they enter the report, and the report contains no script and sets a Content-Security-Policy of `default-src 'none'`.
- **Oversized or malformed input**: files above 64 MiB, lines above 1,048,576 characters, nesting deeper than 16 levels, paths above 4096 characters, more than 10,000 dependencies per task, and more than 100,000 tasks are rejected with a `TimelineException`. A cut last line is ignored and reported.
- **Invalid data**: a task that ends before it starts, duplicate paths and dependency cycles are rejected with explicit error codes.
- **Error text**: exception messages are cut to 200 characters, and task names in messages are cut to 100 characters.
- **Deserialization**: the reader is a hand-written JSON parser; no Java serialization is used.

Not defended:

- **The init script is trusted code**: it runs with the privileges of the build and writes the file named by `-PbuildTimeline.output`; it does not check that path.
- **No integrity or authenticity of the timeline**: the file is read as given; anyone who can write it can change the reported times and dependencies.
- **Memory use**: a file up to 64 MiB is read into memory at once.
- **Report file permissions**: the HTML file is written with the default permissions of the Java runtime; the library does not encrypt it.
- **Other tools**: the library does not check the content of builds it did not record.

To report a vulnerability, open a private security advisory in the repository.
