# Downloader
## Purpose
Downloader is a Kotlin command-line application. Its purpose is to download multiple images from 
online image galleries and image-hosting pages. It can inspect a gallery, discover image resources, 
and save the images.


The primary and recommended mode is **AUTOMATED** mode. It uses intelligent page, link, and image selection rather than requiring a fixed page layout from the user.

It is more of a proof of concept than a killer app.
## Building
Build the project with Maven:
```sh
mvn package
```
Then run `main.InternetEater` from an IDE or with a Kotlin/Java executable launch configuration.
## Usage
```text
[options] <gallery-url> [page-type]
```
The page type is optional and defaults to **AUTOMATED** (`1`). For example:
```text
-n https://example.com/gallery
```
Options may appear before or after the URL and optional page-type argument.
## Command-line options
| Option | Long option | Behavior |
|---|---|---|
| `-n` | `--dry-run` | Do not download image files or the index page. |
| `-d` | `--download-index` | Download index pages for debugging. |
| `-s` | `--single-threaded` | Download items consecutively using a single thread. |
| `-t` | `--terminate-ssl` | Convert HTTPS URLs to HTTP. |
| `-c` | `--reject-invalid-certs` | Enable TLS certificate validation (default: accepts all certificates). |
Options may be combined:
```text
-n -t https://example.com/gallery
```
Options may also be placed after the URL and page-type arguments:
```text
https://example.com/gallery -n -t
```

## Automated mode
Automated gallery downloading is the default. You may omit the page type or specify `1`:
```text
<gallery-url> [1]
```
For example:
```text
https://example.com/gallery
```
The automated handler creates a downloader that skips files that already exist.
## Other page types
The command-line interface also defines older page-layout modes. These modes are not known to work reliably with current sites and are therefore not the recommended interface.
| Page type | Description |
|---|---|
| `1` | **AUTOMATED — recommended mode** |
| `2` | Rabbit hole — legacy support, reliability uncertain |
| `3` | Page of images — legacy support, reliability uncertain |
| `4` | Thumbnail page — legacy support, reliability uncertain |
| `5` | Thumbnails linking to HTML pages — legacy support, reliability uncertain |
## Output
The downloader waits for active download work to finish before printing `Done.` Downloads may include image files and, when enabled, a saved copy of the initial page.

## License
This project is licensed under the Apache License 2.0. See the [LICENSE](LICENSE) file for details.