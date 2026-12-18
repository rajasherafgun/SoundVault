# Distribution and source notices

The combined Sound Vault Android application is distributed under the GNU General Public License, version 3 (GPL-3.0-only). See [COPYING](COPYING) for the full text. The existing [MIT license](LICENSE) and copyright notice continue to apply to the Expo template. Dependencies retain their own licenses. The Sound Vault artwork in the repository is included for redistribution with the application under GPLv3.

## Source inventory

- The application source and Android module are in [src](src) and [modules/music-downloader](modules/music-downloader).
- [youtubedl-android](https://github.com/yausername/youtubedl-android) provides the library, common and ffmpeg artifacts at version 0.18.1. Their published Maven metadata declares GPLv3. These artifacts include the downloader, Python, QuickJS, FFmpeg and FFprobe. See [the published artifacts](https://repo.maven.apache.org/maven2/io/github/junkfood02/youtubedl-android/).
- [yt-dlp](https://github.com/yt-dlp/yt-dlp), [CPython](https://github.com/python/cpython), [QuickJS](https://bellard.org/quickjs/) and [FFmpeg](https://ffmpeg.org/) have separate upstream sources and licensing terms.
- [package-lock.json](package-lock.json) records the JavaScript dependency versions, registry locations and integrity hashes.

The ARM64 FFmpeg and Python archives, FFmpeg, FFprobe, Python, QuickJS and raw yt-dlp matched the Git blob IDs in the [0.18.1 source tree](https://github.com/yausername/youtubedl-android/tree/0.18.1). The upstream tree itself contains compiled files. The [artifact hashes](fdroid/README.md#maven-artifact-checksums) track the Maven inputs.

Before binary distribution, verify the corresponding source, build options and required notices for the exact embedded versions, including bundled codecs such as x264. Upstream project links alone do not establish that correspondence.
