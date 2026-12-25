# plugin-subtitle

Dev Desk plugin `subtitle`, using [tool-subtitle-core](../../../tool-core/tool-subtitle-core/README.md). Tool: `SubtitleTool` (subtitles of a video in its spoken language, optionally added to the video as a soft track). It does not translate.

## Requirements and configuration

`ffmpeg`, `ffprobe`, `whisper-cli` and a model file must be on the machine running Dev Desk, configured with the `SUBTITLE_*` environment variables described in [tool-subtitle-core](../../../tool-core/tool-subtitle-core/README.md#configuration). `SUBTITLE_WHISPER_MODEL` is required.

## Input

Give exactly one of:

- **Video file**: an upload, limited to 20 MB by the app.
- **Path**: the absolute path of a video on the machine running Dev Desk. Anyone who can use Dev Desk can read any video the app can read this way.

## Output

A zip with `.srt`, `.vtt` and, when muxing is on and speech was found, the subtitled video. The same files stay in `<data dir>/runs/<run>/output/` of the plugin and are not removed automatically; the input and its folder are never written to. When the zip would exceed 200 MB the video is left out and the result shows its path.
