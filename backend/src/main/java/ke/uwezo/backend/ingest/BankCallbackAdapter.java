package ke.uwezo.backend.ingest;

import org.springframework.stereotype.Component;

@Component
public class BankCallbackAdapter implements ProviderCallbackPort {

	private final CallbackTranslation translation;

	public BankCallbackAdapter(CallbackTranslation translation) {
		this.translation = translation;
	}

	@Override
	public boolean supports(String providerCode) {
		return "BANK".equals(providerCode);
	}

	@Override
	public TranslatedCallback translate(ProviderCallbackCommand command) {
		return translation.translate(command);
	}

}
