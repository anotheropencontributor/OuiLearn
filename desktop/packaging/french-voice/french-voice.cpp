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
// The voice and eSpeak NG's data are in the program's own folder, where build.sh puts them.

#include <algorithm>
#include <cmath>
#include <cstdint>
#include <cstdlib>
#include <exception>
#include <filesystem>
#include <iostream>
#include <iterator>
#include <stdexcept>
#include <string>
#include <vector>

#include <dlfcn.h>
#include <piper.h>
#include <pulse/simple.h>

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

// PulseAudio's library is looked for here instead of being linked. jpackage has the .deb ask for whatever
// its programs are linked with, down to the libraries of PulseAudio itself, and some of those have other
// names in Debian than in the Ubuntu that builds the package, so it couldn't be installed there.
template <typename Function> static Function *pulse(const char *name) {
    void *library = dlopen("libpulse-simple.so.0", RTLD_NOW);
    void *found = library ? dlsym(library, name) : nullptr;
    if (!found) throw std::runtime_error(std::string("No PulseAudio library with ") + name);
    return reinterpret_cast<Function *>(found);
}

static int read_aloud(const std::string &text, float speed) {
    const auto open = pulse<decltype(pa_simple_new)>("pa_simple_new");
    const auto play = pulse<decltype(pa_simple_write)>("pa_simple_write");
    const auto finish = pulse<decltype(pa_simple_drain)>("pa_simple_drain");

    const std::filesystem::path folder = std::filesystem::canonical("/proc/self/exe").parent_path();
    piper_synthesizer *voice = piper_create((folder / "siwis.onnx").c_str(), nullptr, (folder / "espeak-ng-data").c_str());
    if (!voice) return 1;
    piper_synthesize_options options = piper_default_synthesize_options(voice);
    options.length_scale *= length_scale(PACE * speed);
    if (piper_synthesize_start(voice, text.c_str(), &options) != PIPER_OK) return 1;

    pa_simple *sound = nullptr;
    std::vector<int16_t> samples;
    int status;
    do {
        piper_audio_chunk chunk;
        status = piper_synthesize_next(voice, &chunk);
        if (status < 0) return 1;
        if (chunk.num_samples == 0) continue;
        if (!sound) {
            const pa_sample_spec spec{PA_SAMPLE_S16NE, static_cast<uint32_t>(chunk.sample_rate), 1};
            sound = open(nullptr, "OuiLearn", PA_STREAM_PLAYBACK, nullptr, "French voice", &spec, nullptr, nullptr, nullptr);
            if (!sound) return NO_SOUND;
        } else {
            samples.assign(static_cast<size_t>(chunk.sample_rate * REST / speed), 0);
            if (play(sound, samples.data(), samples.size() * sizeof(int16_t), nullptr) < 0) return NO_SOUND;
        }
        samples.resize(chunk.num_samples);
        std::transform(chunk.samples, chunk.samples + chunk.num_samples, samples.begin(),
                       [](float s) { return static_cast<int16_t>(std::lround(std::clamp(s, -1.0f, 1.0f) * 32767)); });
        if (play(sound, samples.data(), samples.size() * sizeof(int16_t), nullptr) < 0) return NO_SOUND;
    } while (status != PIPER_DONE);
    if (sound && finish(sound, nullptr) < 0) return NO_SOUND;
    return 0;
}

int main(int argc, char **argv) {
    const float speed = argc == 2 ? std::strtof(argv[1], nullptr) : 0;
    if (!(speed > 0)) return 2;
    const std::string text{std::istreambuf_iterator<char>(std::cin), {}};
    try {
        return read_aloud(text, speed);
    } catch (const std::exception &e) {
        std::cerr << e.what() << '\n';
        return 1;
    }
}
