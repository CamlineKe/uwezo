package ke.uwezo.backend.ingest;

import org.springframework.stereotype.Component;

@Component
public class FakeCallbackAdapter implements ProviderCallbackPort {

	private final CallbackTranslation translation;

	public FakeCallbackAdapter(CallbackTranslation translation) {
		this.translation = translation;
	}

	@Override
	public boolean supports(String providerCode) {
		return "FAKE".equals(providerCode);
	}

	@Override
	public TranslatedCallback translate(ProviderCallbackCommand command) {
		return translation.translate(command);
	}

}
