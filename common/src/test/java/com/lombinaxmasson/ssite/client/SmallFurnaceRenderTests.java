package com.lombinaxmasson.ssite.client;

import com.lombinaxmasson.ssite.machine.AodTier;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;

/** Checks the actual renderer vertex stream without opening a window or initializing OpenGL. */
public final class SmallFurnaceRenderTests {
    private static final int LIGHT = 0x00D00090;

    public static void main(String[] args) throws IOException {
        int groups = 0;
        for (var kind : SmallFurnaceRenderer.Kind.values()) {
            ObjMesh mesh = ObjMesh.load("/assets/ssite/obj/" + kind.name().toLowerCase(Locale.ROOT) + ".obj");
            check(!mesh.groups().isEmpty(), kind + " model must load");
            for (float yaw : new float[]{0, 90, 180, 270}) {
                for (float progress : new float[]{0, .15F, .3F, .45F, .6F, .8F, 1}) {
                    RecordingSink sink = new RecordingSink();
                    for (ObjMesh.Group group : mesh.groups()) {
                        PoseStack stack = new PoseStack();
                        stack.translate(.5, 0, .5);
                        stack.mulPose(Axis.YP.rotationDegrees(-yaw));
                        stack.translate(-.5, 0, -.5);
                        if (kind == SmallFurnaceRenderer.Kind.LARGE_AOD) stack.translate(0, -1, 2);
                        SmallFurnaceRenderer.poseGroup(stack, group.name(), kind, progress);
                        int start = sink.vertices.size();
                        sink.drawGroup(stack, null, group, LIGHT);
                        verifyGroup(group, stack, sink.vertices.subList(start, sink.vertices.size()));
                        if (kind == SmallFurnaceRenderer.Kind.AOD) {
                            for (Vertex v : sink.vertices.subList(start, sink.vertices.size())) {
                                check(v.x >= -1E-5F && v.x <= 1.00001F && v.z >= -1E-5F && v.z <= 1.00001F
                                        && v.y >= 0 && v.y <= 2, "Small AOD stays inside its two blocks");
                                if (progress == 1 && group.name().equals("lid")) {
                                    check(Math.max(Math.abs(v.x - .5F), Math.abs(v.z - .5F)) > .16F,
                                            "Open lid clears the central charge path");
                                }
                            }
                        }
                        check(sink.vertices.size() % 4 == 0, "groups must not share an incomplete quad");
                        groups++;
                    }
                }
            }
            if (kind == SmallFurnaceRenderer.Kind.LARGE_AOD) {
                verifyLargeContacts(mesh);
                verifyLargeAodVbo(mesh);
            } else if (kind == SmallFurnaceRenderer.Kind.AOD) {
                verifySmallAod(mesh);
                verifyTierTextures(mesh);
            } else {
                verifyContacts(mesh);
            }
            verifySurface(kind);
        }
        System.out.println("SmallFurnaceRenderTests: " + groups
                + " group/pose checks passed; three models, four facings, seven animation poses, contact faces, live surfaces, AOD tier textures and large AOD VBO batches.");
    }

    private static void verifySmallAod(ObjMesh mesh) {
        RecordingSink sink = new RecordingSink();
        for (var group : mesh.groups()) {
            sink.drawGroup(new PoseStack(), null, group, LIGHT);
        }
        for (Vector3f normal : List.of(new Vector3f(0, -1, 0), new Vector3f(1, 0, 0), new Vector3f(-1, 0, 0),
                new Vector3f(0, 0, 1), new Vector3f(0, 0, -1))) {
            float total = 0;
            for (int i = 0; i < sink.vertices.size(); i += 4) {
                Vertex a = sink.vertices.get(i), b = sink.vertices.get(i + 1), c = sink.vertices.get(i + 2);
                if (!onBoundary(a, normal) || !onBoundary(b, normal) || !onBoundary(c, normal)) continue;
                Vector3f cross = edge(a, b).cross(edge(a, c));
                check(cross.dot(normal) > 0, "Small AOD contact faces outward");
                total += cross.length() * .5F;
            }
            // One square foot, one trapezoid and one straight wall end at the shoulder.
            near(total, normal.y == -1 ? 1 : .125F + .25F * .75F + .4375F * .5F, "Small AOD block contact");
        }
    }

    private static boolean onBoundary(Vertex v, Vector3f normal) {
        return normal.dot(v.x, v.y, v.z) == Math.max(0, normal.x + normal.z);
    }

    private static void verifyTierTextures(ObjMesh mesh) throws IOException {
        var wall = mesh.groups().stream().filter(g -> g.name().equals("body")).findFirst().orElseThrow();
        float[] vertices = wall.triangles();
        int side = 0;
        while (side < vertices.length && vertices[side + 5] != 1) side += ObjMesh.FLOATS_PER_TRIANGLE;
        check(side < vertices.length, "Small AOD has a flat side for connections");
        float u = (vertices[side + 3] + vertices[side + 11] + vertices[side + 19]) / 3;
        float v = (vertices[side + 4] + vertices[side + 12] + vertices[side + 20]) / 3;
        var colors = new HashSet<Integer>();
        BufferedImage reference = null;
        for (var tier : AodTier.values()) {
            String path = "/assets/ssite/textures/machine/aod/" + tier.suffix() + ".png";
            try (var stream = SmallFurnaceRenderTests.class.getResourceAsStream(path)) {
                check(stream != null, "Missing tier atlas " + path);
                var image = ImageIO.read(stream);
                check(image != null, "Unreadable tier atlas " + path);
                if (reference == null) reference = image;
                check(image.getWidth() == reference.getWidth() && image.getHeight() == reference.getHeight(),
                        "AOD atlases share the same UV layout");
                int color = image.getRGB((int) (u * image.getWidth()), (int) (v * image.getHeight()));
                check(colors.add(color), "Distinct AOD shell color for " + tier);
                int letters = 0, logo = 0;
                for (int y = 0; y < image.getHeight(); y++) {
                    for (int x = 0; x < image.getWidth(); x++) {
                        int pixel = reference.getRGB(x, y);
                        if (pixel == 0xFFDDD0A7) letters++;
                        else if (pixel == 0xFF21A58E) logo++;
                        else continue;
                        check(pixel == image.getRGB(x, y), "Keep AOD lettering and lid logo untinted for " + tier);
                    }
                }
                check(letters > 0 && logo > 0, "AOD reference includes both lettering and lid logo");
            }
        }
    }

    private static void verifySurface(SmallFurnaceRenderer.Kind kind) {
        boolean octagon = kind == SmallFurnaceRenderer.Kind.AOD;
        float[] heights = kind == SmallFurnaceRenderer.Kind.LARGE_AOD
                ? new float[]{.54F, 3.5F, 4.2F} : new float[]{.21F, .87F, .94F};
        for (float y : heights) {
            RecordingSink sink = new RecordingSink();
            new SmallFurnaceRenderer(sink).drawDisc(kind, new PoseStack(), null, y, 0, 1, 0, 1, LIGHT, 0xFFFFFF);
            check(sink.vertices.size() == (octagon ? 8 : 12) * 4, "Surface follows the vessel outline");
            for (int i = 0; i < sink.vertices.size(); i += 4) {
                Vertex a = sink.vertices.get(i), b = sink.vertices.get(i + 1), c = sink.vertices.get(i + 2);
                check(edge(a, b).cross(edge(a, c)).y > 0 && c.equals(sink.vertices.get(i + 3)), "Surface faces up");
                check(c.u >= 0 && c.u <= 1 && c.v >= 0 && c.v <= 1 && c.light == LIGHT, "Surface UV and light");
                near(c.y, y, "Surface height");
                if (octagon) {
                    float width = y <= .87F ? .32F - .02F * (y - .2F) / .67F : .30F - .023F * (y - .87F) / .204F;
                    float x = Math.abs(c.x - .5F), z = Math.abs(c.z - .5F);
                    near(Math.max(x, z), width + .012F, "Surface overlaps the flat inner wall");
                    near(Math.min(x, z), .5F * Math.max(x, z), "Surface reaches the chamfered corner");
                }
            }
        }
    }

    private static void verifyLargeAodVbo(ObjMesh mesh) {
        var batches = ObjVboMesh.partition(SmallFurnaceRenderer.LargeAodBatch.class,
                mesh.groups(), SmallFurnaceRenderer::largeAodBatch);
        var body = SmallFurnaceRenderer.LargeAodBatch.BODY;
        var bath = SmallFurnaceRenderer.LargeAodBatch.BATH;
        var lid = SmallFurnaceRenderer.LargeAodBatch.LID;
        check(batches.size() == 3, "Large AOD has three VBO batches");
        check(batches.get(bath).stream().map(ObjMesh.Group::name).toList().equals(List.of("bath")),
                "Only the molten bath can be hidden");
        check(batches.get(lid).stream().map(ObjMesh.Group::name).toList().equals(List.of("lid")),
                "Only the lid moves; the hinge mount stays on the body");
        check(batches.get(body).equals(mesh.groups().stream()
                        .filter(group -> !List.of("bath", "lid").contains(group.name())).toList()),
                "VBO keeps the order of the fixed OBJ groups");

        for (float yaw : new float[]{0, 90, 180, 270}) {
            for (float progress : new float[]{0, .15F, .3F, .45F, .6F, .8F, 1}) {
                PoseStack pose = new PoseStack();
                pose.translate(.5, 0, .5);
                pose.mulPose(Axis.YP.rotationDegrees(-yaw));
                pose.translate(-.5, -1, 1.5);
                var bodyPose = new Matrix4f(pose.last().pose());
                var bodyNormal = new Matrix3f(pose.last().normal());
                pose.pushPose();
                SmallFurnaceRenderer.poseGroup(pose, "lid", SmallFurnaceRenderer.Kind.LARGE_AOD, progress);
                var lidPose = new Matrix4f(pose.last().pose());
                var lidNormal = new Matrix3f(pose.last().normal());
                pose.popPose();

                var submitted = new ArrayList<SmallFurnaceRenderer.LargeAodBatch>();
                int[] triangles = {0};
                SmallFurnaceRenderer.drawLargeAodVbo((batch, stack, light, rgb) -> {
                    submitted.add(batch);
                    triangles[0] += batches.get(batch).stream().mapToInt(group -> group.triangles().length / 24).sum();
                    check(stack.last().pose().equals(batch == lid ? lidPose : bodyPose)
                                    && stack.last().normal().equals(batch == lid ? lidNormal : bodyNormal),
                            "VBO pose and normals match the original renderer");
                    check(light == LIGHT && rgb == 0xFFFFFF, "VBO preserves sampled light and neutral tint");
                }, pose, progress, LIGHT);
                check(submitted.equals(List.of(body, lid)),
                        "Large AOD draws the body and lid; the live surface replaces the baked bath");
                check(triangles[0] == 3318, "Large AOD submits exactly the visible triangles");
                check(pose.last().pose().equals(bodyPose) && pose.last().normal().equals(bodyNormal),
                        "VBO lid draw restores the caller's pose");
            }
        }
    }

    private static void verifyLargeContacts(ObjMesh mesh) {
        for (String name : new String[]{"heat_contact", "port_oxygen", "port_argon", "port_casting"}) {
            var group = mesh.groups().stream().filter(g -> g.name().equals(name)).findFirst().orElseThrow();
            float[] data = group.triangles();
            int axis = name.equals("heat_contact") ? 1 : name.equals("port_casting") ? 2 : 0;
            float plane = axis == 1 ? 0 : axis == 2 ? -2 : 3;
            Vector3f outward = axis == 1 ? new Vector3f(0,-1,0) : axis == 2 ? new Vector3f(0,0,-1) : new Vector3f(1,0,0);
            float total = 0;
            for (int i=0; i<data.length; i+=24) {
                if (Math.abs(data[i+axis]-plane)>1E-5 || Math.abs(data[i+8+axis]-plane)>1E-5 || Math.abs(data[i+16+axis]-plane)>1E-5) continue;
                Vector3f a = new Vector3f(data[i],data[i+1],data[i+2]);
                Vector3f b = new Vector3f(data[i+8],data[i+9],data[i+10]);
                Vector3f c = new Vector3f(data[i+16],data[i+17],data[i+18]);
                Vector3f cross = b.sub(a).cross(c.sub(a));
                check(cross.dot(outward)>0, name+": port faces outward");
                total += cross.length() * .5F;
            }
            near(total, axis == 1 ? 9 : 1, name+": full world-aligned contact plane");
        }
    }

    private static void verifyGroup(ObjMesh.Group group, PoseStack stack, List<Vertex> vertices) {
        float[] data = group.triangles();
        int triangles = data.length / 24;
        check(data.length % 24 == 0, group.name() + ": complete source triangles");
        check(vertices.size() == triangles * 4,
                group.name() + ": QUADS needs four submitted vertices per source triangle; expected "
                        + triangles * 4 + " but got " + vertices.size());
        for (int t = 0; t < triangles; t++) {
            List<Vertex> quad = vertices.subList(t * 4, t * 4 + 4);
            // Blaze3D expands each quad with indices 0,1,2,2,3,0. The second must be degenerate.
            check(area(quad.get(2), quad.get(3), quad.get(0)) < 1E-8F,
                    group.name() + ": no spurious triangle joining unrelated OBJ faces");
            check(quad.get(2).equals(quad.get(3)), group.name() + ": duplicate full last corner, including UV/light/normal");
            for (int corner = 0; corner < 3; corner++) {
                int i = t * 24 + corner * 8;
                Vertex actual = quad.get(corner);
                Vector3f expected = stack.last().pose().transformPosition(new Vector3f(data[i], data[i + 1], data[i + 2]));
                near(actual.x, expected.x, "position x");near(actual.y, expected.y, "position y");near(actual.z, expected.z, "position z");
                near(actual.u, data[i + 3], "texture u");near(actual.v, data[i + 4], "texture v");
                check(actual.light == LIGHT, "packed light is preserved");
                near(actual.nx * actual.nx + actual.ny * actual.ny + actual.nz * actual.nz, 1, "unit normal");
            }
            Vector3f cross = edge(quad.get(0), quad.get(1)).cross(edge(quad.get(0), quad.get(2)));
            check(cross.dot(quad.get(0).nx, quad.get(0).ny, quad.get(0).nz) > 0,
                    group.name() + ": winding must agree with transformed normal for backface culling");
        }
    }

    private static void verifyContacts(ObjMesh mesh) {
        for (String name : new String[]{"bottom", "north", "east", "south", "west"}) {
            ObjMesh.Group group = mesh.groups().stream().filter(g -> g.name().equals("contact_" + name)).findFirst().orElseThrow();
            RecordingSink sink = new RecordingSink();
            sink.drawGroup(new PoseStack(), null, group, LIGHT);
            float area = 0;
            Vector3f outward = switch (name) {
                case "bottom" -> new Vector3f(0, -1, 0);
                case "north" -> new Vector3f(0, 0, -1);
                case "east" -> new Vector3f(1, 0, 0);
                case "south" -> new Vector3f(0, 0, 1);
                default -> new Vector3f(-1, 0, 0);
            };
            for (int i = 0; i < sink.vertices.size(); i += 4) {
                Vertex a = sink.vertices.get(i), b = sink.vertices.get(i + 1), c = sink.vertices.get(i + 2);
                Vector3f cross = edge(a, b).cross(edge(a, c));
                check(cross.dot(outward) > 0, name + ": visible from outside the machine");
                area += cross.length() * .5F;
            }
            near(area, name.equals("bottom") ? 1 : .75F, name + ": full contact area survives the QUADS pass");
        }
    }

    private static Vector3f edge(Vertex a, Vertex b) {return new Vector3f(b.x - a.x, b.y - a.y, b.z - a.z);}
    private static float area(Vertex a, Vertex b, Vertex c) {return edge(a, b).cross(edge(a, c)).length() * .5F;}
    private static void near(float actual, float expected, String message) {check(Float.isFinite(actual) && Math.abs(actual - expected) < 1E-5F, message);}
    private static void check(boolean condition, String message) {if (!condition) throw new AssertionError(message);}

    private record Vertex(float x, float y, float z, float u, float v, float nx, float ny, float nz, int light) {}
    private static final class RecordingSink implements MeshSink {
        final List<Vertex> vertices = new ArrayList<>();
        @Override
        public void vertex(VertexConsumer buffer, float x, float y, float z, float u, float v,
                           float nx, float ny, float nz, int packedLight) {
            vertices.add(new Vertex(x, y, z, u, v, nx, ny, nz, packedLight));
        }
    }
}
