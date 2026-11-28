#!/usr/bin/env python3
"""
Converte um vídeo MP4 com fundo branco em uma imagem animada APNG com fundo transparente,
no formato que o mod "Simple Custom Early Loading" aceita (cada quadro completo, sem otimização
de pixels iguais).

Uso:
    python3 nova_to_apng.py ENTRADA.mp4 SAIDA.png [altura] [fps]

Exemplo:
    python3 nova_to_apng.py nova.mp4 nova_loading.png 440 12

Precisa de: ffmpeg, python3 e as bibliotecas Pillow, numpy e scipy:
    pip install pillow numpy scipy        (no Ubuntu, se pedir: acrescente --break-system-packages)

Como o fundo é tirado:
    O fundo é o branco ligado às bordas da imagem. Só ele fica transparente; o branco "de dentro"
    do personagem (como a calça) é preservado, porque não encosta nas bordas.
"""
import glob
import os
import struct
import subprocess
import sys
import tempfile
import zlib
from io import BytesIO

import numpy as np
from PIL import Image
from scipy import ndimage

WHITE_THRESHOLD = 246   # canais acima disso (de 255) contam como "fundo branco"
EDGE_ALPHA = 150        # transparência parcial da borda do personagem (suaviza o contorno)


def extract_frames(video, folder, height, fps):
    pattern = os.path.join(folder, "f_%04d.png")
    subprocess.run(
        ["ffmpeg", "-loglevel", "error", "-i", video, "-an",
         "-vf", f"fps={fps},scale=-2:{height}:flags=lanczos", pattern],
        check=True)
    return sorted(glob.glob(os.path.join(folder, "f_*.png")))


def remove_white_background(path):
    rgb = np.array(Image.open(path).convert("RGB"))
    white = rgb.min(axis=2) >= WHITE_THRESHOLD
    labels, _ = ndimage.label(white)
    border_ids = set(np.unique(np.concatenate(
        [labels[0, :], labels[-1, :], labels[:, 0], labels[:, -1]]))) - {0}
    background = np.isin(labels, list(border_ids))
    alpha = np.where(background, 0, 255).astype(np.uint8)
    edge = ndimage.binary_dilation(background, iterations=1) & ~background
    alpha[edge] = EDGE_ALPHA
    return Image.fromarray(np.dstack([rgb, alpha]), "RGBA")


def idat_data(image):
    """PNG de um quadro -> bytes comprimidos (conteúdo dos blocos IDAT juntos)."""
    buffer = BytesIO()
    image.save(buffer, format="PNG", optimize=True)
    data = buffer.getvalue()
    pos = 8
    parts = []
    while pos < len(data):
        length, = struct.unpack(">I", data[pos:pos + 4])
        kind = data[pos + 4:pos + 8]
        if kind == b"IDAT":
            parts.append(data[pos + 8:pos + 8 + length])
        pos += 12 + length
    return b"".join(parts)


def chunk(kind, payload):
    body = kind + payload
    return struct.pack(">I", len(payload)) + body + struct.pack(">I", zlib.crc32(body) & 0xFFFFFFFF)


def write_apng(frames, path, fps):
    width, height = frames[0].size
    out = bytearray(b"\x89PNG\r\n\x1a\n")
    out += chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0))
    out += chunk(b"acTL", struct.pack(">II", len(frames), 0))  # 0 = repete para sempre
    seq = 0
    for index, frame in enumerate(frames):
        # Quadro completo (sem deslocamento), dispose_op=0 e blend_op=0 (SOURCE):
        # cada quadro substitui tudo, inclusive a transparência.
        out += chunk(b"fcTL", struct.pack(">IIIIIHHBB", seq, width, height, 0, 0, 1, fps, 0, 0))
        seq += 1
        data = idat_data(frame)
        if index == 0:
            out += chunk(b"IDAT", data)
        else:
            out += chunk(b"fdAT", struct.pack(">I", seq) + data)
            seq += 1
    out += chunk(b"IEND", b"")
    with open(path, "wb") as handle:
        handle.write(out)


def main():
    if len(sys.argv) < 3:
        print(__doc__)
        sys.exit(1)
    video, output = sys.argv[1], sys.argv[2]
    height = int(sys.argv[3]) if len(sys.argv) > 3 else 440
    fps = int(sys.argv[4]) if len(sys.argv) > 4 else 12

    with tempfile.TemporaryDirectory() as tmp:
        files = extract_frames(video, tmp, height, fps)
        print(f"{len(files)} quadros extraídos")
        frames = [remove_white_background(f) for f in files]
    write_apng(frames, output, fps)
    size_mb = os.path.getsize(output) / (1024 * 1024)
    print(f"Pronto: {output} ({len(frames)} quadros, {frames[0].size[0]}x{frames[0].size[1]}, {size_mb:.1f} MB)")


if __name__ == "__main__":
    main()
