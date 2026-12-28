#!/usr/bin/env python3
"""Extract sprite atlas for the Shadow from its breathing loop video.

Usage:
    python extract_atlas.py video/V03.mp4 --cols 8 --out src/main/resources/shadow

Produces:
    shadow.png    - atlas grid
    shadow.atlas  - libGDX atlas file
"""
import argparse, sys

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("video", help="path to source mp4/webm (e.g. video/V03.mp4)")
    ap.add_argument("--cols", type=int, default=8)
    ap.add_argument("--rows", type=int, default=1)
    ap.add_argument("--out", default="src/main/resources/shadow")
    ap.add_argument("--fps", type=float, default=0, help="sample every N seconds if >0")
    a = ap.parse_args()

    try:
        import cv2, numpy as np
    except ImportError:
        sys.exit("need opencv-python: pip install opencv-python numpy")

    import os
    os.makedirs(a.out, exist_ok=True)

    cap = cv2.VideoCapture(a.video)
    if not cap.isOpened():
        sys.exit(f"cannot open {a.video}")
    ok, frame = cap.read()
    if not ok:
        sys.exit("cannot read first frame")

    frames = []
    if a.fps > 0:
        fps = cap.get(cv2.CAP_PROP_FPS) or 30
        step = max(1, int(fps / a.fps))
    else:
        # uniform sampling over the whole clip
        total = int(cap.get(cv2.CAP_PROP_FRAME_COUNT)) or 300
        step = max(1, total // (a.cols * a.rows))

    idx = 0
    while ok and len(frames) < a.cols * a.rows:
        if idx % step == 0:
            frames.append(frame.copy())
        ok, frame = cap.read()
        idx += 1
    cap.release()

    if not frames:
        sys.exit("no frames extracted")
    cols = min(a.cols, len(frames))
    rows = (len(frames) + cols - 1) // cols
    fh, fw = frames[0].shape[:2]

    # pad to power-of-two-ish grid is optional; keep simple grid
    atlas = np.zeros((rows * fh, cols * fw, 3), dtype=np.uint8)
    for i, f in enumerate(frames):
        r, c = divmod(i, cols)
        atlas[r*fh:(r+1)*fh, c*fw:(c+1)*fw] = f

    png_path = os.path.join(a.out, "shadow.png")
    cv2.imwrite(png_path, atlas)
    print(f"atlas: {png_path} ({cols*fw}x{rows*fh}), {len(frames)} frames")

    atlas_path = os.path.join(a.out, "shadow.atlas")
    with open(atlas_path, "w") as f:
        f.write("shadow\nsize: %d,%d\nformat: RGB\nfilter: Linear,Linear\nrepeat: none\n" % (cols*fw, rows*fh))
        for i in range(len(frames)):
            r, c = divmod(i, cols)
            x, y = c*fw, (rows-1-r)*fh  # libGDX y-axis is bottom-up
            f.write("frame_%d\n  rotate: 0\n  xy: %d, %d\n  size: %d, %d\n  orig: %d, %d\n  offset: 0, 0\n  index: -1\n"
                    % (i, x, y, fw, fh, fw, fh))
    print(f"atlas file: {atlas_path}")

if __name__ == "__main__":
    main()
