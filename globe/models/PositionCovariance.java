package controller.globe.models;

import java.awt.Color;
import java.util.random.RandomGenerator;

import controller.globe.math.Vector3;
import controller.globe.math.Vertex;

/** Positive-definite XYZ position covariance in squared local model units, centered at the entity origin. */
public final class PositionCovariance {

    //========
    // Fields
    //========

    private final double[][] lower = new double[3][3];

    //==============
    // Constructors
    //==============

    public PositionCovariance(double[][] matrix) {
        // velocity and other state dimensions must be excluded by the caller
        if (matrix == null || matrix.length != 3) throw new IllegalArgumentException("Expected 3x3 covariance");

        for (double[] row : matrix) {
            if (row == null || row.length != 3) throw new IllegalArgumentException("Expected three columns");

            for (double value : row) {
                if (!Double.isFinite(value)) throw new IllegalArgumentException("Nonfinite covariance");
            }
        }

        // cholesky gives a transform L such that L times its transpose equals the covariance
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j <= i; j++) {
                double value = matrix[i][j];
                double scale = Math.max(Math.abs(value), Math.abs(matrix[j][i]));

                if (Math.abs(value - matrix[j][i]) > scale * 1e-10) {
                    throw new IllegalArgumentException("Covariance must be symmetric");
                }

                for (int k = 0; k < j; k++) {
                    value -= lower[i][k] * lower[j][k];
                }

                // a collapsed axis has no enclosed three-dimensional volume
                if (i == j && !(value > 0)) {
                    throw new IllegalArgumentException("Expected positive definite covariance");
                }

                lower[i][j] = (i == j) ? Math.sqrt(value) : value / lower[j][j];
            }
        }
    }

    //=========
    // Methods
    //=========

    /** Map an independent unit-variance sample into a correlated local offset. */
    public Vector3 offset(double x, double y, double z) {
        double first = lower[0][0] * x;
        double second = lower[1][0] * x + lower[1][1] * y;
        double third = lower[2][0] * x + lower[2][1] * y + lower[2][2] * z;

        return new Vector3((float) first, (float) second, (float) third);
    }

    /** Draw synthetic Gaussian offsets for visualization. */
    public Vector3[] sample(int count, RandomGenerator random) {
        if (count < 0) throw new IllegalArgumentException("Negative sample count");

        Vector3[] samples = new Vector3[count];

        for (int i = 0; i < count; i++) {
            samples[i] = offset(random.nextGaussian(), random.nextGaussian(), random.nextGaussian());
        }

        return samples;
    }

    /** Transform a sphere of the requested Mahalanobis radius. Color alpha sets surface opacity. */
    public Model ellipsoid(double sigma, Color color) {
        if (!(sigma > 0 && Double.isFinite(sigma))) {
            throw new IllegalArgumentException("Expected positive radius");
        }

        Sphere sphere = new Sphere(1, 20, 40, color);
        Model shell = new Model();
        shell.color = color;
        shell.minimumBrightness = .5f;

        for (Triangle triangle : sphere.triangles) {
            transform(triangle.v0, sigma);
            transform(triangle.v1, sigma);
            transform(triangle.v2, sigma);
            shell.triangles.add(triangle);
        }

        return shell;
    }

    //==================
    // Internal Methods
    //==================

    private void transform(Vertex vertex, double sigma) {
        Vector3 unit = vertex.pos;
        Vector3 position = offset(unit.x * sigma, unit.y * sigma, unit.z * sigma);

        // solve the transposed triangular system for the transformed surface normal
        double z = unit.z / lower[2][2];
        double y = (unit.y - lower[2][1] * z) / lower[1][1];
        double x = (unit.x - lower[1][0] * y - lower[2][0] * z) / lower[0][0];
        double length = Math.hypot(x, Math.hypot(y, z));

        vertex.setNormal((float) (x / length), (float) (y / length), (float) (z / length));
        vertex.setPos(position);
    }

}

