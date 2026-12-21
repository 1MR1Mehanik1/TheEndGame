package gcapi_model_animation.api.gcma.render.built;

import org.joml.Vector3f;

public class GCmaVertex {
    public final Vector3f position;
    public float textureU;
    public float textureV;

    public GCmaVertex(float x, float y, float z) {
        this.position = new Vector3f(x, y, z);
    }

    public GCmaVertex(Vector3f posIn, float texU, float texV) {
        this.position = new Vector3f(posIn);
        this.textureU = texU;
        this.textureV = texV;
    }

    public GCmaVertex setTextureUV(float texU, float texV) {
        return new GCmaVertex(this.position, texU, texV);
    }
}