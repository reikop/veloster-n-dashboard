"""Reproduce the previous tyre illustration offline with Blender Cycles.

    python3.13 -m pip install bpy==5.3.1 numpy
    python3.13 scripts/car3d_tpms.py [output.png]

For comparison only. Run from a standalone interpreter outside the APK build.
The artwork uses “2022 Hyundai Veloster N” by Ddiaz Design, CC BY-NC-SA 4.0.
See apps/dashboard/assets/car3d/LICENSE.txt for sources, changes and licence.
"""

import math
import struct
import sys
from pathlib import Path

import bpy
import numpy as np
from mathutils import Vector

root = Path(__file__).resolve().parents[1] / "apps/dashboard/assets/car3d"


def chunks():
    """Read the packed version 3 layout documented in car3d_model.py."""
    data = (root / "veloster_n.bin").read_bytes()
    tag, version, count = struct.unpack_from("<4sII", data)
    assert tag == b"VN3D" and version == 3
    offset = 12
    for i in range(count):
        shader, motion, group, _, px, py, pz, n, m = struct.unpack_from("<4B3f2I", data, offset)
        offset += 24
        v = np.frombuffer(data, dtype="3<f4,3<i2,<u2,4u1,2<u2", count=n, offset=offset)
        offset += 28 * n
        tri = np.frombuffer(data, dtype="<u2", count=m, offset=offset).reshape(-1, 3)
        offset += (2 * m + 3) & ~3
        yield (
            shader,
            motion,
            group,
            v["f0"] + (px, py, pz),
            v["f1"] / 32767.0,
            v["f2"],
            v["f3"],
            v["f4"] / 65535.0,
            tri,
        )


def main(path):
    # Run as a standalone job, with an empty scene.
    bpy.ops.wm.read_factory_settings(use_empty=True)
    scene = bpy.context.scene
    scene.render.engine = "CYCLES"
    scene.cycles.samples = 192
    scene.cycles.use_denoising = True
    scene.cycles.max_bounces = 4
    scene.cycles.transparent_max_bounces = 5
    scene.render.film_transparent = True
    scene.render.resolution_x = 128
    scene.render.resolution_y = 256
    scene.render.resolution_percentage = 100
    scene.render.image_settings.file_format = "PNG"
    scene.render.image_settings.color_mode = "RGBA"
    scene.render.filepath = str(path)
    scene.view_settings.view_transform = "AgX"
    scene.view_settings.look = "AgX - Medium High Contrast"
    scene.world = bpy.data.worlds.new("studio")
    scene.world.color = (0.105, 0.138, 0.19)

    def obj(name, data):
        node = bpy.data.objects.new(name, data)
        scene.collection.objects.link(node)
        return node

    def material(name, rgb, roughness, metal=0.0, coat=0.0, clear=0.0):
        m = bpy.data.materials.new(name)
        graph = m.node_tree
        shader = graph.nodes.get("Principled BSDF")
        for key, value in [
            ("Base Color", (*rgb, 1)),
            ("Metallic", metal),
            ("Roughness", roughness),
            ("Coat Weight", coat),
            ("Coat Roughness", 0.12),
        ]:
            shader.inputs[key].default_value = value
        if name == "trim":
            color = graph.nodes.new("ShaderNodeVertexColor")
            color.layer_name = "color"
            graph.links.new(color.outputs[0], shader.inputs["Base Color"])
        if name == "lamps":
            for filename, target in (("lamp_base.png", "Base Color"), ("lamp_glow.png", "Emission Color")):
                tex = graph.nodes.new("ShaderNodeTexImage")
                tex.image = bpy.data.images.load(str((root / filename).resolve()))
                graph.links.new(tex.outputs[0], shader.inputs[target])
            shader.inputs["Emission Strength"].default_value = 2.0
        if clear:
            transparent = graph.nodes.new("ShaderNodeBsdfTransparent")
            mix = graph.nodes.new("ShaderNodeMixShader")
            mix.inputs[0].default_value = clear
            graph.links.new(transparent.outputs[0], mix.inputs[2])
            graph.links.new(shader.outputs[0], mix.inputs[1])
            graph.links.new(mix.outputs[0], graph.nodes.get("Material Output").inputs[0])
        return m

    materials = [
        material("trim", (0.02, 0.02, 0.02), 0.37, 0.12, 0.1),
        material("Performance Blue", (0.060, 0.28, 0.65), 0.28, 0.50, 0.64),
        material("window", (0.002, 0.006, 0.015), 0.148, 0.14, 0.105, 0.185),
        material("lens", (0.21, 0.24, 0.31), 0.19, 0.18, 0.1, 0.85),
        material("lamps", (0.04, 0.04, 0.04), 0.21, 0.68),
        material("plate", (0.015, 0.015, 0.015), 0.5),
    ]

    def coords(a):
        """CarModel left/up/front axes become Blender right/front/up."""
        return np.column_stack((-a[:, 0], a[:, 2], a[:, 1]))

    # Material slots are selected using the mesh paint flag and the lamp/window opacity.
    for i, (kind, motion, part, v, n, group, rgba, uv, faces) in enumerate(chunks()):
        if motion == 3 and part == 7:
            continue  # engine compartment under the closed bonnet
        mesh = bpy.data.meshes.new("body%02d" % i)
        mesh.from_pydata(coords(v).tolist(), [], faces.tolist())
        mesh.update()
        for mat in materials:
            mesh.materials.append(mat)
        idx = faces[:, 0]
        if kind == 0:
            colors = mesh.color_attributes.new(name="color", type="FLOAT_COLOR", domain="POINT")
            color = (rgba / 255.0) ** 2.2
            color[:, 3] = 1
            colors.data.foreach_set("color", color.astype("f").ravel())
            slot = (group[idx] == 8).astype("i")
        elif kind == 2:
            slot = np.where(rgba[idx, 3] > 100, 2, 3)
        else:
            slot = np.full(len(faces), 4 if kind == 1 else 5)
            tex = mesh.uv_layers.new(name="UVMap")
            tex.data.foreach_set("uv", (uv[faces.flatten()] * (1, -1) + (0, 1)).astype("f").flatten())
        mesh.polygons.foreach_set("material_index", slot.astype("i"))
        mesh.polygons.foreach_set("use_smooth", np.ones(len(faces), dtype=bool))
        mesh.normals_split_custom_set_from_vertices(coords(n).tolist())
        obj(mesh.name, mesh)

    def light(name, position, energy, w, h, rgb, target=(0, 0, 0.6)):
        d = bpy.data.lights.new(name, "AREA")
        d.energy = energy
        d.color = rgb
        d.shape = "RECTANGLE"
        d.size = w
        d.size_y = h
        ob = obj(name, d)
        ob.location = position
        ob.rotation_euler = (Vector(target) - ob.location).to_track_quat("-Z", "Y").to_euler()
        return ob

    light("left", (-3, 0, 3.8), 355, 0.21, 6.7, (0.77, 0.9, 1))
    light("right", (3, 0, 3.1), 385, 0.37, 7.5, (0.77, 0.86, 1))
    light("front", (0, 3.6, 2.9), 90, 3.6, 0.15, (0.94, 0.98, 1))
    light("rear", (0, -3.5, 3), 230, 3.3, 0.17, (0.67, 0.8, 1))
    light("key", (-3, 4.6, 6.5), 120, 0.35, 9, (0.93, 0.98, 1)).rotation_euler.rotate_axis("Z", 0.82)
    light("rim", (-2.7, 0, 0.4), 110, 0.5, 5.6, (0.31, 0.53, 1))
    light("rim2", (2.7, 0, 0.4), 105, 0.5, 5.6, (0.31, 0.56, 1))

    cam = bpy.data.cameras.new("top")
    cam.type = "ORTHO"
    cam.ortho_scale = 4.56
    camera = obj("Camera", cam)
    a = math.radians(23)
    camera.location = (0, 9 * math.sin(a), 0.77 + 9 * math.cos(a))
    camera.rotation_euler = (-a, 0, 0)
    scene.camera = camera
    bpy.ops.render.render(write_still=True)


if __name__ == "__main__":
    main(Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else Path.cwd() / "veloster_tpms-legacy.png")
