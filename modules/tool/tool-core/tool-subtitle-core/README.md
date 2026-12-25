# tool-subtitle-core

Generates subtitles for a video with [whisper.cpp](https://github.com/ggml-org/whisper.cpp) and adds them to the video with [ffmpeg](https://ffmpeg.org). Everything runs locally.

For `talk.mp4` spoken in Vietnamese it writes, next to the video or in `--out`:

- `talk.vi.srt` and `talk.vi.vtt` (UTF-8)
- `talk.subtitled.mp4`, a copy of the video with a soft subtitle track

## Requirements

`ffmpeg`, `ffprobe` and `whisper-cli`, plus a whisper.cpp model file. On macOS:

```bash
brew install ffmpeg whisper-cpp
```

On other systems install ffmpeg with the package manager and build whisper.cpp as described in its README.

Download a model once (`base` is a good start; `small`, `medium` and `large-v3-turbo` are more accurate and slower):

```bash
mkdir -p ~/whisper-models
curl -L -o ~/whisper-models/ggml-base.bin https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-base.bin
export SUBTITLE_WHISPER_MODEL="$HOME/whisper-models/ggml-base.bin"
```

Models ending in `.en` only transcribe English.

## Run

```
java -jar target/tool-subtitle-core-*-all.jar <video> [--lang code|auto] [--out dir] [--model path] [--no-mux]
```

```bash
java -jar target/tool-subtitle-core-*-all.jar talk.mp4
java -jar target/tool-subtitle-core-*-all.jar talk.mkv --lang vi --out subtitles
java -jar target/tool-subtitle-core-*-all.jar talk.mp4 --model ~/whisper-models/ggml-small.bin --no-mux
```

The created paths are printed. Existing files with the same names are overwritten; the input video is never modified. Exit code: `0` success, `1` processing error, `2` usage or configuration error.

| Option | Default | Meaning |
| --- | --- | --- |
| `--lang` | `auto` | Spoken language (ISO 639-1 code); `auto` detects it |
| `--out` | folder of the video | Output folder |
| `--model` | `SUBTITLE_WHISPER_MODEL` | whisper.cpp model file |
| `--no-mux` | mux on | Only write `.srt` and `.vtt` |

## Configuration

| Variable | Default | Meaning |
| --- | --- | --- |
| `SUBTITLE_FFMPEG_PATH` | `ffmpeg` | ffmpeg executable |
| `SUBTITLE_FFPROBE_PATH` | `ffprobe` | ffprobe executable |
| `SUBTITLE_WHISPER_CLI_PATH` | `whisper-cli` | whisper.cpp executable |
| `SUBTITLE_WHISPER_MODEL` | none (required without `--model`) | Model file |
| `SUBTITLE_WHISPER_THREADS` | whisper.cpp default | Number of threads |
| `SUBTITLE_TIMEOUT_MINUTES` | `60` | Time limit of each external command |

## Soft subtitle tracks

Subtitles are not burned into the picture. The video and audio streams are copied without re-encoding and the subtitle is added as a separate track that the player can turn on or off; existing subtitle tracks are kept.

| Container | Subtitle codec |
| --- | --- |
| `.mp4`, `.m4v`, `.mov` | `mov_text` |
| `.mkv` | `srt` |
| `.webm` | `webvtt` |

Other containers can only be used with `--no-mux`. When no speech is detected, empty subtitle files are written and no video is created.

## Use as a library

`SubtitleService.create(SubtitleConfig, CommandRunner)` wires the default implementations and `generate(SubtitleRequest)` runs the whole flow; the Dev Desk plugin [plugin-subtitle](../../tool-dev-desk/tool-dev-desk-plugins/plugin-subtitle/README.md) uses both. `SpeechToTextEngine` is the extension point for another recognizer, `WhisperCppEngine` is the only implementation. `SubtitleMuxer` accepts several `SubtitleTrack`s at once.
