"""Stage the verified Captain files for the Windows x64 installer."""

import argparse
import hashlib
from pathlib import Path
import shutil
import tempfile
import urllib.request
import zipfile

ROOT = Path(__file__).resolve().parents[1]
MODEL_FILENAME = "captain.gguf"
MODEL_UPSTREAM = "https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF"
MODEL_COMMIT = "9217f5db79a29953eb74d5343926648285ec7e67"
MODEL_URL = f"{MODEL_UPSTREAM}/resolve/{MODEL_COMMIT}/qwen2.5-0.5b-instruct-q4_0.gguf"
MODEL_SHA256 = "7671c0c304e6ce5a7fc577bcb12aba01e2c155cc2efd29b2213c95b18edaf6ed"
LICENSE_SHA256 = "832dd9e00a68dd83b3c3fb9f5588dad7dcf337a0db50f7d9483f310cd292e92e"
RUNTIME_BUILD = "b12843"
RUNTIME_ARCHIVE = f"llama-{RUNTIME_BUILD}-bin-win-cpu-x64.zip"
RUNTIME_URL = f"https://github.com/ggml-org/llama.cpp/releases/download/{RUNTIME_BUILD}/{RUNTIME_ARCHIVE}"
RUNTIME_SHA256 = "53cc9a5e7a796398a86b0665ff07a360735ad070ee13e4fdd69f68950ff1b44c"
RUNTIME_FILES = {
    "llama-server.exe", "llama-server-impl.dll", "llama-common.dll", "llama.dll",
    "mtmd.dll", "libomp.dll", "LICENSE-LLVM-OpenMP", "ggml.dll", "ggml-base.dll",
}


def materialize(source, url, target):
    if source:
        shutil.copyfile(source, target)
        return
    request = urllib.request.Request(url, headers={"User-Agent": "Anchor-release-packaging/1"})
    with urllib.request.urlopen(request, timeout=120) as download, target.open("wb") as output:
        shutil.copyfileobj(download, output)


def verify_sha256(path, expected):
    with path.open("rb") as stream:
        digest = hashlib.file_digest(stream, "sha256").hexdigest()
    if digest != expected:
        raise ValueError(f"Checksum mismatch for {path.name}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--model", type=Path, help="Use a verified local Captain model")
    parser.add_argument("--model-license", type=Path, help="Use a verified local copy of the model license")
    parser.add_argument("--runtime", type=Path, help="Use a verified local upstream runtime archive")
    args = parser.parse_args()

    output = ROOT / "desktopApp/build/captain-distribution/windows-x64/captain"
    output.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=output.parent.parent) as scratch:
        scratch = Path(scratch)
        model = scratch / MODEL_FILENAME
        model_license = scratch / "Captain-LICENSE.txt"
        archive = scratch / RUNTIME_ARCHIVE
        materialize(args.model, MODEL_URL, model)
        verify_sha256(model, MODEL_SHA256)
        materialize(args.model_license, f"{MODEL_UPSTREAM}/resolve/{MODEL_COMMIT}/LICENSE", model_license)
        verify_sha256(model_license, LICENSE_SHA256)
        materialize(args.runtime, RUNTIME_URL, archive)
        verify_sha256(archive, RUNTIME_SHA256)

        files = scratch / "runtime"
        files.mkdir()
        with zipfile.ZipFile(archive) as bundle:
            for entry in bundle.infolist():
                name = Path(entry.filename).name
                if name in RUNTIME_FILES or (name.startswith("ggml-") and name.endswith(".dll")):
                    with bundle.open(entry) as source, (files / name).open("wb") as destination:
                        shutil.copyfileobj(source, destination)
        if not all((files / name).is_file() for name in RUNTIME_FILES):
            raise ValueError("Windows Captain runtime archive is incomplete")
        shutil.copyfile(ROOT / "licenses/llama.cpp-MIT.txt", files / "llama.cpp-MIT.txt")
        output.mkdir(exist_ok=True)
        shutil.copytree(files, output, dirs_exist_ok=True)
        model_license.replace(output / model_license.name)
        model.replace(output / MODEL_FILENAME)
    print("Staged verified Captain assets for the Windows x64 installer")


if __name__ == "__main__":
    main()
