package com.ruivo.energyshield.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 球面上的戈德堡多面体：二十面体细分后取对偶，得到若干五边形和六边形。
 * 频率 2 时是 12 个五边形加 30 个六边形，共 60 个面，顶点 80 个，棱 120 条。
 * 纯 Java，不依赖游戏类，方便单独测试。
 */
final class ShieldGeometry {
    static final class Face {
        final int sides;
        final float[] corners; // sides * 3，单位向量，从球外看为逆时针
        final float[] normal;  // 面中心方向的单位向量
        final float s1, s2, s3;

        Face(int sides, float[] corners, float[] normal, float s1, float s2, float s3) {
            this.sides = sides;
            this.corners = corners;
            this.normal = normal;
            this.s1 = s1;
            this.s2 = s2;
            this.s3 = s3;
        }
    }

    static final class Edge {
        final float[] a, b;
        final float seed;

        Edge(float[] a, float[] b, float seed) {
            this.a = a;
            this.b = b;
            this.seed = seed;
        }
    }

    static final class Node {
        final float[] p;
        final float seed;

        Node(float[] p, float seed) {
            this.p = p;
            this.seed = seed;
        }
    }

    final Face[] faces;
    final Edge[] edges;
    final Node[] nodes;
    final int pentagons, hexagons;

    private ShieldGeometry(Face[] faces, Edge[] edges, Node[] nodes, int pentagons, int hexagons) {
        this.faces = faces;
        this.edges = edges;
        this.nodes = nodes;
        this.pentagons = pentagons;
        this.hexagons = hexagons;
    }

    static ShieldGeometry build(int freq) {
        if (freq < 1 || freq > 5) throw new IllegalArgumentException("frequency out of range: " + freq);
        float phi = (1f + (float) Math.sqrt(5.0)) / 2f;
        float[][] ico = {
                {0, 1, phi}, {0, -1, phi}, {0, 1, -phi}, {0, -1, -phi},
                {1, phi, 0}, {-1, phi, 0}, {1, -phi, 0}, {-1, -phi, 0},
                {phi, 0, 1}, {-phi, 0, 1}, {phi, 0, -1}, {-phi, 0, -1},
        };
        for (int i = 0; i < ico.length; i++) ico[i] = normalise(ico[i][0], ico[i][1], ico[i][2]);
        // 取距离最近的三元组作为二十面体的面，避免手写面表时顶点编号对不上。
        float nearest = Float.MAX_VALUE;
        for (int i = 0; i < ico.length; i++) {
            for (int j = i + 1; j < ico.length; j++) {
                float dx = ico[i][0] - ico[j][0], dy = ico[i][1] - ico[j][1], dz = ico[i][2] - ico[j][2];
                float d = dx * dx + dy * dy + dz * dz;
                if (d < nearest) nearest = d;
            }
        }
        float limit = nearest * 1.08f;
        List<int[]> icoTri = new ArrayList<>();
        for (int i = 0; i < ico.length; i++) {
            for (int j = i + 1; j < ico.length; j++) {
                if (dist2(ico[i], ico[j]) > limit) continue;
                for (int k = j + 1; k < ico.length; k++) {
                    if (dist2(ico[i], ico[k]) > limit || dist2(ico[j], ico[k]) > limit) continue;
                    icoTri.add(new int[]{i, j, k});
                }
            }
        }

        // 1. 细分二十面体，顶点按量化坐标去重后投影到单位球面。
        List<float[]> verts = new ArrayList<>();
        Map<String, Integer> lookup = new HashMap<>();
        List<int[]> tris = new ArrayList<>();
        if (icoTri.size() != 20) throw new IllegalStateException("expected 20 icosahedron faces");
        for (int[] tri : icoTri) {
            float[] a = ico[tri[0]], b = ico[tri[1]], c = ico[tri[2]];
            if (!outward(a, b, c)) {
                float[] swap = b;
                b = c;
                c = swap;
            }
            int[][] grid = new int[freq + 1][freq + 1];
            for (int i = 0; i <= freq; i++) {
                for (int j = 0; j <= freq - i; j++) {
                    int k = freq - i - j;
                    float[] p = normalise(
                            (a[0] * k + b[0] * i + c[0] * j) / freq,
                            (a[1] * k + b[1] * i + c[1] * j) / freq,
                            (a[2] * k + b[2] * i + c[2] * j) / freq);
                    grid[i][j] = vertexIndex(verts, lookup, p);
                }
            }
            for (int i = 0; i < freq; i++) {
                for (int j = 0; j < freq - i; j++) {
                    tris.add(oriented(verts, grid[i][j], grid[i + 1][j], grid[i][j + 1]));
                    if (i + j + 1 < freq) {
                        tris.add(oriented(verts, grid[i + 1][j], grid[i + 1][j + 1], grid[i][j + 1]));
                    }
                }
            }
        }

        // 2. 每个细分三角形的重心是球面上的一个顶点（对偶顶点）。
        int triCount = tris.size();
        float[][] centroid = new float[triCount][];
        for (int t = 0; t < triCount; t++) {
            int[] tri = tris.get(t);
            float[] p0 = verts.get(tri[0]), p1 = verts.get(tri[1]), p2 = verts.get(tri[2]);
            centroid[t] = normalise((p0[0] + p1[0] + p2[0]) / 3f, (p0[1] + p1[1] + p2[1]) / 3f, (p0[2] + p1[2] + p2[2]) / 3f);
        }

        // 3. 围绕每个细分顶点，把相邻三角形按角度排序，围成一个对偶面。
        List<List<Integer>> around = new ArrayList<>();
        for (int v = 0; v < verts.size(); v++) around.add(new ArrayList<>());
        for (int t = 0; t < triCount; t++) {
            int[] tri = tris.get(t);
            for (int v : tri) around.get(v).add(t);
        }
        List<Face> faceList = new ArrayList<>();
        int pent = 0, hex = 0;
        for (int v = 0; v < verts.size(); v++) {
            float[] n = verts.get(v);
            float[] u = perpendicular(n);
            float[] w = cross(n, u);
            List<Integer> ring = new ArrayList<>(around.get(v));
            ring.sort(Comparator.comparingDouble(t -> {
                float[] c = centroid[t];
                float dx = c[0] - n[0], dy = c[1] - n[1], dz = c[2] - n[2];
                return Math.atan2(dx * w[0] + dy * w[1] + dz * w[2], dx * u[0] + dy * u[1] + dz * u[2]);
            }));
            int sides = ring.size();
            if (sides == 5) pent++;
            else if (sides == 6) hex++;
            float[] corners = new float[sides * 3];
            float sx = 0, sy = 0, sz = 0;
            for (int i = 0; i < sides; i++) {
                float[] c = centroid[ring.get(i)];
                corners[i * 3] = c[0];
                corners[i * 3 + 1] = c[1];
                corners[i * 3 + 2] = c[2];
                sx += c[0];
                sy += c[1];
                sz += c[2];
            }
            float[] centre = normalise(sx, sy, sz);
            faceList.add(new Face(sides, corners, centre, hash(v, 11), hash(v, 37), hash(v, 73)));
        }

        // 4. 相邻两个三角形重心的连线是一条棱，用无序对去重。
        Map<Long, Edge> edgeMap = new HashMap<>();
        for (Face f : faceList) {
            for (int i = 0; i < f.sides; i++) {
                float[] a = corner(f, i), b = corner(f, (i + 1) % f.sides);
                int ia = cornerTriangle(a, centroid), ib = cornerTriangle(b, centroid);
                int lo = Math.min(ia, ib), hi = Math.max(ia, ib);
                long key = (long) lo * 100000L + hi;
                if (!edgeMap.containsKey(key)) {
                    edgeMap.put(key, new Edge(a, b, hash(lo * 131 + hi, 5)));
                }
            }
        }

        // 5. 顶点即各三角形的重心。
        List<Node> nodeList = new ArrayList<>(triCount);
        for (int t = 0; t < triCount; t++) nodeList.add(new Node(centroid[t], hash(t, 97)));

        return new ShieldGeometry(faceList.toArray(new Face[0]), edgeMap.values().toArray(new Edge[0]),
                nodeList.toArray(new Node[0]), pent, hex);
    }

    private static int cornerTriangle(float[] corner, float[][] centroid) {
        for (int i = 0; i < centroid.length; i++) {
            float[] c = centroid[i];
            if (Math.abs(c[0] - corner[0]) < 1e-5f && Math.abs(c[1] - corner[1]) < 1e-5f && Math.abs(c[2] - corner[2]) < 1e-5f) return i;
        }
        throw new IllegalStateException("corner has no source triangle");
    }

    private static float[] corner(Face f, int i) {
        return new float[]{f.corners[i * 3], f.corners[i * 3 + 1], f.corners[i * 3 + 2]};
    }

    private static int vertexIndex(List<float[]> verts, Map<String, Integer> lookup, float[] p) {
        String key = Math.round(p[0] * 20000f) + "," + Math.round(p[1] * 20000f) + "," + Math.round(p[2] * 20000f);
        Integer found = lookup.get(key);
        if (found != null) return found;
        int index = verts.size();
        verts.add(p);
        lookup.put(key, index);
        return index;
    }

    private static int[] oriented(List<float[]> verts, int i0, int i1, int i2) {
        float[] a = verts.get(i0), b = verts.get(i1), c = verts.get(i2);
        float[] n = cross(new float[]{b[0] - a[0], b[1] - a[1], b[2] - a[2]}, new float[]{c[0] - a[0], c[1] - a[1], c[2] - a[2]});
        float dot = n[0] * (a[0] + b[0] + c[0]) + n[1] * (a[1] + b[1] + c[1]) + n[2] * (a[2] + b[2] + c[2]);
        return dot >= 0 ? new int[]{i0, i1, i2} : new int[]{i0, i2, i1};
    }

    private static float dist2(float[] a, float[] b) {
        float dx = a[0] - b[0], dy = a[1] - b[1], dz = a[2] - b[2];
        return dx * dx + dy * dy + dz * dz;
    }

    private static boolean outward(float[] a, float[] b, float[] c) {
        float[] n = cross(new float[]{b[0] - a[0], b[1] - a[1], b[2] - a[2]}, new float[]{c[0] - a[0], c[1] - a[1], c[2] - a[2]});
        float dot = n[0] * (a[0] + b[0] + c[0]) + n[1] * (a[1] + b[1] + c[1]) + n[2] * (a[2] + b[2] + c[2]);
        return dot >= 0;
    }

    private static float[] perpendicular(float[] n) {
        float[] up = Math.abs(n[1]) < 0.9f ? new float[]{0, 1, 0} : new float[]{1, 0, 0};
        float[] c = cross(up, n);
        return normalise(c[0], c[1], c[2]);
    }

    static float[] normalise(float x, float y, float z) {
        float len = (float) Math.sqrt(x * x + y * y + z * z);
        if (len < 1e-9f) return new float[]{0, 1, 0};
        return new float[]{x / len, y / len, z / len};
    }

    static float[] cross(float[] a, float[] b) {
        return new float[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    static float dot(float[] a, float[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    /** 0 到 1 的确定性伪随机数。 */
    static float hash(int i, int salt) {
        int z = i * 0x9E3779B9 + salt * 0x85EBCA6B;
        z ^= z >>> 16;
        z *= 0x7FEB352D;
        z ^= z >>> 15;
        z *= 0x846CA68B;
        z ^= z >>> 16;
        return (z >>> 8) * (1f / 16777216f);
    }
}
