/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
 *
 * Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
 * the GPL allows.
 */

// Reads the French text on its input aloud with Piper: ouilearn-french-voice <speed, 1 is normal>.
// It plays one sentence while it makes the next, so a long text starts as soon as a short one.
// With "raw" after the speed, the sound goes to its output instead, as 16-bit samples, for a check on
// a computer that can't play any.
// The voice and eSpeak NG's data are in the program's own folder, where build.sh puts them.

#include <algorithm>
#include <cmath>
#include <cstdint>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <exception>
#include <filesystem>
#include <iostream>
#include <iterator>
#include <stdexcept>
#include <string>
#include <vector>

#include <piper.h>
#ifdef _WIN32
#include <deque>
#include <fcntl.h>
#include <io.h>
#include <windows.h>
#include <mmsystem.h>
#else
#include <dlfcn.h>
#include <pulse/simple.h>
#endif

// What to exit with when the voice works and the sound doesn't. The app then takes another voice for this
// text only, and tries again with the next.
static const int NO_SOUND = 4;

// Siwis reads faster than Piper's other French voices and the voices of phones, and hardly stops after a
// sentence. At a speed of 1 it is slowed to 0.88 of its own pace, and rests this many seconds longer there.
static const float PACE = 0.88f;
static const float REST = 0.25f;

// The length scale that makes a text 1 / pace times as long. Each sound also takes a part of its time, about
// a fifth of the whole, that no scale changes (measured on ten texts at five scales).
static float length_scale(float pace) {
    const float fixed = 0.196f;
    return std::max((1 / pace - fixed) / (1 - fixed), 0.1f);
}

typedef std::vector<int16_t> Samples;

#ifdef _WIN32
// Windows plays the pieces it is handed one after another.
class Sound {
    struct Piece {
        Samples samples;
        WAVEHDR header;
    };
    HWAVEOUT device = nullptr;
    HANDLE played = CreateEventW(nullptr, FALSE, FALSE, nullptr);
    std::deque<Piece> pieces;
    DWORD rate = 0;

public:
    bool open(uint32_t samples_a_second) {
        rate = samples_a_second;
        const WAVEFORMATEX format{WAVE_FORMAT_PCM, 1, rate, rate * 2, 2, 16, 0};
        return waveOutOpen(&device, WAVE_MAPPER, &format, reinterpret_cast<DWORD_PTR>(played), 0, CALLBACK_EVENT) == MMSYSERR_NOERROR;
    }

    bool play(const Samples &samples) {
        // One piece plays and two wait, or a long text would be made all at once.
        while (pieces.size() > 2) {
            if (!finish_first()) return false;
        }
        Piece &piece = pieces.emplace_back(Piece{samples, {}});
        piece.header.lpData = reinterpret_cast<LPSTR>(piece.samples.data());
        piece.header.dwBufferLength = static_cast<DWORD>(piece.samples.size() * sizeof(int16_t));
        return waveOutPrepareHeader(device, &piece.header, sizeof(WAVEHDR)) == MMSYSERR_NOERROR &&
               waveOutWrite(device, &piece.header, sizeof(WAVEHDR)) == MMSYSERR_NOERROR;
    }

    bool finish() {
        while (!pieces.empty()) {
            if (!finish_first()) return false;
        }
        return true;
    }

private:
    // Waits until the first piece was heard. Headphones that are unplugged can leave it unplayed for good.
    bool finish_first() {
        Piece &piece = pieces.front();
        const DWORD longest = static_cast<DWORD>(piece.samples.size() * 1000 / rate) + 5000;
        while (!(static_cast<const volatile DWORD &>(piece.header.dwFlags) & WHDR_DONE)) {
            if (WaitForSingleObject(played, longest) != WAIT_OBJECT_0) return false;
        }
        waveOutUnprepareHeader(device, &piece.header, sizeof(WAVEHDR));
        pieces.pop_front();
        return true;
    }
};

// Piper and eSpeak NG can't open every path on Windows, such as one with an accent in it. So the program
// goes to its own folder, and the names from there are plain.
static std::filesystem::path own_folder() {
    std::wstring program(32768, L'\0');
    program.resize(GetModuleFileNameW(nullptr, program.data(), static_cast<DWORD>(program.size())));
    std::filesystem::current_path(std::filesystem::path(program).parent_path());
    return {};
}
#else
// PulseAudio's library is looked for here instead of being linked. jpackage has the .deb ask for whatever
// its programs are linked with, down to the libraries of PulseAudio itself, and some of those have other
// names in Debian than in the Ubuntu that builds the package, so it couldn't be installed there.
template <typename Function> static Function *pulse(const char *name) {
    void *library = dlopen("libpulse-simple.so.0", RTLD_NOW);
    void *found = library ? dlsym(library, name) : nullptr;
    if (!found) throw std::runtime_error(std::string("No PulseAudio library with ") + name);
    return reinterpret_cast<Function *>(found);
}

class Sound {
    decltype(pa_simple_new) *const start = pulse<decltype(pa_simple_new)>("pa_simple_new");
    decltype(pa_simple_write) *const write = pulse<decltype(pa_simple_write)>("pa_simple_write");
    decltype(pa_simple_drain) *const drain = pulse<decltype(pa_simple_drain)>("pa_simple_drain");
    pa_simple *stream = nullptr;

public:
    bool open(uint32_t samples_a_second) {
        const pa_sample_spec spec{PA_SAMPLE_S16NE, samples_a_second, 1};
        stream = start(nullptr, "OuiLearn", PA_STREAM_PLAYBACK, nullptr, "French voice", &spec, nullptr, nullptr, nullptr);
        return stream;
    }
    bool play(const Samples &samples) { return write(stream, samples.data(), samples.size() * sizeof(int16_t), nullptr) >= 0; }
    bool finish() { return drain(stream, nullptr) >= 0; }
};

static std::filesystem::path own_folder() { return std::filesystem::canonical("/proc/self/exe").parent_path(); }
#endif

// Hands the samples to the program's output.
class Raw {
public:
    bool open(uint32_t) { return true; }
    bool play(const Samples &samples) { return std::fwrite(samples.data(), sizeof(int16_t), samples.size(), stdout) == samples.size(); }
    bool finish() { return std::fflush(stdout) == 0; }
};

template <typename Output> static int read_aloud(const std::string &text, float speed) {
    // Left for the system to clean up: Windows may still be reading the samples when a failure ends the program.
    Output &sound = *new Output;
    const std::filesystem::path folder = own_folder();
    piper_synthesizer *voice = piper_create((folder / "siwis.onnx").string().c_str(), nullptr, (folder / "espeak-ng-data").string().c_str());
    if (!voice) return 1;
    piper_synthesize_options options = piper_default_synthesize_options(voice);
    options.length_scale *= length_scale(PACE * speed);
    if (piper_synthesize_start(voice, text.c_str(), &options) != PIPER_OK) return 1;

    bool open = false;
    int status;
    do {
        piper_audio_chunk chunk;
        status = piper_synthesize_next(voice, &chunk);
        if (status < 0) return 1;
        if (chunk.num_samples == 0) continue;
        if (open) {
            if (!sound.play(Samples(static_cast<size_t>(chunk.sample_rate * REST / speed)))) return NO_SOUND;
        } else if (!sound.open(static_cast<uint32_t>(chunk.sample_rate))) {
            return NO_SOUND;
        }
        open = true;
        Samples samples(chunk.num_samples);
        std::transform(chunk.samples, chunk.samples + chunk.num_samples, samples.begin(),
                       [](float s) { return static_cast<int16_t>(std::lround(std::clamp(s, -1.0f, 1.0f) * 32767)); });
        if (!sound.play(samples)) return NO_SOUND;
    } while (status != PIPER_DONE);
    return open && !sound.finish() ? NO_SOUND : 0;
}

int main(int argc, char **argv) {
#ifdef _WIN32
    // Windows would change line ends, and stop at a Ctrl Z.
    _setmode(_fileno(stdin), _O_BINARY);
    _setmode(_fileno(stdout), _O_BINARY);
#endif
    const float speed = argc >= 2 ? std::strtof(argv[1], nullptr) : 0;
    const bool raw = argc == 3 && std::strcmp(argv[2], "raw") == 0;
    if (!(speed > 0) || (argc != 2 && !raw)) return 2;
    const std::string text{std::istreambuf_iterator<char>(std::cin), {}};
    try {
        return raw ? read_aloud<Raw>(text, speed) : read_aloud<Sound>(text, speed);
    } catch (const std::exception &e) {
        std::cerr << e.what() << '\n';
        return 1;
    }
}
