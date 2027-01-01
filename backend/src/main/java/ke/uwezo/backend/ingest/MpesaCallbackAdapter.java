package ke.uwezo.backend.ingest;

import org.springframework.stereotype.Component;

@Component
public class MpesaCallbackAdapter implements ProviderCallbackPort {

	private final CallbackTranslation translation;

	public MpesaCallbackAdapter(CallbackTranslation translation) {
		this.translation = translation;
	}

	@Override
	public boolean supports(String providerCode) {
		return "MPESA".equals(providerCode);
	}

	@Override
	public TranslatedCallback translate(ProviderCallbackCommand command) {
		return translation.translate(command);
	}

}
