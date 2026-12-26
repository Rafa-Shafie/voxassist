package site.rafashafie.voxassist.dominio;

/** Um dado informado desrespeita uma regra das specs. O campo diz onde está o problema. */
public class RegraVioladaException extends IllegalArgumentException {

    private final String campo;

    public RegraVioladaException(String campo, String mensagem) {
        super(mensagem);
        this.campo = campo;
    }

    public String campo() {
        return campo;
    }
}
