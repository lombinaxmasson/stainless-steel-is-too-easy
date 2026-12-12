package com.lombinaxmasson.ssite.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Vector3f;

/**
 * Emits OBJ groups through the loader's Blaze3D vertex API.
 */
public interface MeshSink {
    void vertex(VertexConsumer buffer, float x, float y, float z, float u, float v,
                float nx, float ny, float nz, int packedLight);

    default void vertex(VertexConsumer buffer, float x, float y, float z, float u, float v,
                        float nx, float ny, float nz, int packedLight, int rgb) {
        vertex(buffer, x, y, z, u, v, nx, ny, nz, packedLight);
    }

    default void drawGroup(PoseStack pose, VertexConsumer buffer, ObjMesh.Group group, int light) {
        drawGroup(pose, buffer, group, light, 0xFFFFFF);
    }

    default void drawGroup(PoseStack pose, VertexConsumer buffer, ObjMesh.Group group, int light, int rgb) {
        var transform = pose.last();
        Vector3f point = new Vector3f(), normal = new Vector3f();
        float[] data = group.triangles();
        for (int start = 0; start < data.length; start += ObjMesh.FLOATS_PER_TRIANGLE) {
            // entityCutout indexes QUADS as (0,1,2), (2,3,0). A,B,C,C makes the second triangle degenerate.
            for (int corner = 0; corner < 4; corner++) {
                int i = start + Math.min(corner, 2) * ObjMesh.FLOATS_PER_VERTEX;
                transform.pose().transformPosition(point.set(data[i], data[i + 1], data[i + 2]));
                transform.normal().transform(normal.set(data[i + 5], data[i + 6], data[i + 7])).normalize();
                vertex(buffer, point.x, point.y, point.z, data[i + 3], data[i + 4],
                        normal.x, normal.y, normal.z, light, rgb);
            }
        }
    }
}
