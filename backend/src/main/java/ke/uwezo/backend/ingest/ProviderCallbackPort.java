package ke.uwezo.backend.ingest;

public interface ProviderCallbackPort {

	boolean supports(String providerCode);

	TranslatedCallback translate(ProviderCallbackCommand command);

}
