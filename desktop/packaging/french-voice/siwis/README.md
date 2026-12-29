# The Siwis voice

`fr_FR-siwis-medium.onnx` is the French voice that OuiLearn's Linux packages and its portable Windows version with a voice read with. It is a voice model for [Piper](https://github.com/OHF-Voice/piper1-gpl), used under the [Creative Commons Attribution 4.0 International licence](https://creativecommons.org/licenses/by/4.0/) (CC BY 4.0), whose text is in `CC-BY-4.0.txt`. Nothing in these files was changed. The packages only name the model `siwis.onnx`.

## Who made it

| Part | By | Licence |
| --- | --- | --- |
| The French recordings, [The SIWIS French Speech Synthesis Database](https://doi.org/10.7488/ds/1705) (2017) | Junichi Yamagishi, Pierre-Edouard Honnet, Philip Garner, and Alexandros Lazaridis, of the University of Edinburgh and the Idiap Research Institute. A professional voice talent, whom they don't name, reads. | CC BY 4.0 |
| The voice it was trained from, `en_US-hifi_tts_92-medium`, made with the [Hi-Fi Multi-Speaker English TTS Dataset](https://www.openslr.org/109/) (2021) | Evelina Bakhturina, Vitaly Lavrukhin, Boris Ginsburg, and Yang Zhang, of NVIDIA. Cori Samuel reads, for LibriVox. | CC BY 4.0 |
| The training of both voices | Michael Hansen, for Piper | Piper's makers add no terms of their own, and their collection of voices is published under the MIT licence |

## Where it comes from

The files are from [rhasspy/piper-voices](https://huggingface.co/rhasspy/piper-voices/tree/b35e8d70c72a6e090b48d2886a80bce91d8a9593/fr/fr_FR/siwis/medium) at revision `b35e8d70c72a6e090b48d2886a80bce91d8a9593`, downloaded on 28 December 2026. The model itself is from 9 November 2026.

| File | SHA-256 |
| --- | --- |
| `fr_FR-siwis-medium.onnx` | `b1d946fd68d0347155fa59bce0a018924abbef3c1561181db45ca463d83963ef` |
| `fr_FR-siwis-medium.onnx.json` | `3b3efdbcdcae930c40d8255527170ec5c87bf05e510b67f53d75fd028df40f43` |
| `MODEL_CARD` | `f75d76ec577b5e7a49a7462883d31ef65383022387818a9a0b75bdaf90b9010c` |

An older model has the same file name. [Its model card](https://huggingface.co/rhasspy/piper-voices/blob/v1.0.0/fr/fr_FR/siwis/medium/MODEL_CARD) says that it was trained from the Lessac voice, whose recordings are [for research only](https://github.com/OHF-Voice/piper1-gpl/blob/v1.9.3/docs/LICENSING.md#the-lessac-base-voice), so it can't be shipped. The card of the right one names `hifi_tts_92`.

## What the sources say about the licence

All were read on 28 December 2026.

- The [report on the SIWIS database](https://infoscience.epfl.ch/record/225946/files/Honnet_Idiap-RR-03-2017.pdf) (Idiap, 2017), section 5, offers the recordings "under Creative Commons Attribution 4.0 International (CC BY 4.0) licence".
- The model card of Siwis, beside this file: "License: CC-BY 4.0", and "Finetuned from the U.S. English hifi_tts_92 base model".
- The [model card of hifi_tts_92](https://huggingface.co/rhasspy/piper-voices/blob/b35e8d70c72a6e090b48d2886a80bce91d8a9593/en/en_US/hifi_tts_92/medium/MODEL_CARD): "License: CC BY 4.0 (Hi-Fi Multi-Speaker English TTS Dataset, NVIDIA Corporation)", and "Trained from scratch".
- [OpenSLR's page of the Hi-Fi TTS dataset](https://www.openslr.org/109/): "License: CC BY 4.0".
- Piper's [Commercial use](https://github.com/OHF-Voice/piper1-gpl/blob/v1.9.3/docs/COMMERCIAL_USE.md) lists `fr_FR-siwis-medium` among the voices "whose entire training chain uses recordings whose licenses permit commercial use".
- Piper's [Voice licensing](https://github.com/OHF-Voice/piper1-gpl/blob/v1.9.3/docs/LICENSING.md): "The Piper project makes no license grant of its own over voice models, and adds no restriction of its own either." It asks whoever passes a voice on to keep its model card with it.
