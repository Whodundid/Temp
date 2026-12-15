package e3D;

import java.awt.Color;
import java.util.List;
import java.util.Objects;

import e3D.entity.Entity;
import e3D.rendering.camera.Camera;

/**
 * Ordered render inputs. The camera, list and entities remain live so applications
 * can animate them between frames. Keep them stable during a render call.
 */
public record Scene(
    Camera camera,
    List<? extends Entity> entities,
    Color background,
    SceneAnimation animation
){

    public Scene(Camera camera, List<? extends Entity> entities) {
        this(camera, entities, Color.BLACK);
    }

    public Scene(Camera camera, List<? extends Entity> entities, Color background) {
        this(camera, entities, background, new SceneAnimation());
    }

    public Scene {
        Objects.requireNonNull(animation, "animation");
        Objects.requireNonNull(camera, "camera");
        Objects.requireNonNull(entities, "entities");
        Objects.requireNonNull(background, "background");
    }

}
