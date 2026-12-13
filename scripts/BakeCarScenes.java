package com.veloster.car3d;

import java.awt.image.BufferedImage;
import java.io.BufferedOutputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import javax.imageio.ImageIO;

/**
 * Run when a panorama, its projection or the reflection sampling changes. From the repository root:
 * javac -d build/sky apps/dashboard/src/com/veloster/car3d/CarScene.java scripts/BakeCarScenes.java
 * java -cp build/sky com.veloster.car3d.BakeCarScenes
 * Ships raw RGBA faces compressed by the APK, so the head unit doesn't reproject them on every switch.
 */
public final class BakeCarScenes {
    public static void main(String[] args) throws Exception {
        Path root = Paths.get("apps/dashboard/assets");
        for (int scene = 0; scene < CarScene.COUNT; scene++) {
            BufferedImage image = ImageIO.read(root.resolve(CarScene.FILES[scene]).toFile());
            if (image.getWidth() != 2048 || image.getHeight() != 512) throw new IllegalArgumentException("Panorama size");
            // Two half-size bilinear passes are a 4 x 4 box average.
            int w = image.getWidth() / 4, h = image.getHeight() / 4;
            int[] pixels = new int[w * h];
            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
                int r = 0, g = 0, b = 0;
                for (int j = 0; j < 4; j++) for (int i = 0; i < 4; i++) {
                    int pixel = image.getRGB(x * 4 + i, y * 4 + j);
                    r += (pixel >> 16) & 255;
                    g += (pixel >> 8) & 255;
                    b += pixel & 255;
                }
                pixels[y * w + x] = ((r + 8) / 16 << 16) | ((g + 8) / 16 << 8) | (b + 8) / 16;
            }
            try (OutputStream out = new BufferedOutputStream(Files.newOutputStream(root.resolve(CarScene.cubeFile(scene))))) {
                for (int f = 0; f < 6; f++) out.write(CarScene.cubeFace(pixels, w, h, f, CarScene.CUBE, scene));
            }
        }
    }
}
