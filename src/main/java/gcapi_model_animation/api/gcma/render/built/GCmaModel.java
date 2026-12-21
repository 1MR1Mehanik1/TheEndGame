package gcapi_model_animation.api.gcma.render.built;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class GCmaModel {
    public List<GCmaBone> topLevelBones = new ArrayList<>();
    public int textureWidth;
    public int textureHeight;

    public Optional<GCmaBone> getBone(String name) {
        for (GCmaBone bone : topLevelBones) {
            GCmaBone found = getBoneRecursively(name, bone);
            if (found != null) return Optional.of(found);
        }
        return Optional.empty();
    }

    public GCmaModel makeCopy() {
        GCmaModel copy = new GCmaModel();
        copy.textureWidth = this.textureWidth;
        copy.textureHeight = this.textureHeight;
        for (GCmaBone bone : topLevelBones) { copy.topLevelBones.add(bone.copy()); }
        return copy;
    }

    private GCmaBone getBoneRecursively(String name, GCmaBone bone) {
        if (bone.name.equals(name)) return bone;
        for (GCmaBone child : bone.childBones) {
            if (child.name.equals(name)) return child;
            GCmaBone found = getBoneRecursively(name, child);
            if (found != null) return found;
        }
        return null;
    }
}