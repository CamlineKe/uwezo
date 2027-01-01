package ke.uwezo.backend.ingest;

import java.math.BigDecimal;
import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
class CallbackTranslation {

	private final Duration adapterDelay;

	CallbackTranslation(@Value("${uwezo.ingest.adapter-delay:0s}") Duration adapterDelay) {
		this.adapterDelay = adapterDelay;
	}

	TranslatedCallback translate(ProviderCallbackCommand command) {
		pause();
		BigDecimal amount = parseAmount(command.amount());
		if (!"inflow".equals(command.direction()) && !"outflow".equals(command.direction())) {
			throw new InvalidCallbackException("Direction must be inflow or outflow.");
		}
		if (command.callbackReference() == null || command.callbackReference().isBlank()) {
			throw new InvalidCallbackException("Callback reference is missing.");
		}
		if (command.occurredAt() == null) {
			throw new InvalidCallbackException("Occurred-at is missing.");
		}
		return new TranslatedCallback(
			command.connectionId(),
			command.callbackReference(),
			amount,
			command.direction(),
			command.occurredAt()
		);
	}

	private void pause() {
		if (adapterDelay.isZero() || adapterDelay.isNegative()) {
			return;
		}
		try {
			Thread.sleep(adapterDelay.toMillis());
		} catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new ProviderStaleException();
		}
	}

	private static BigDecimal parseAmount(String amount) {
		try {
			BigDecimal value = new BigDecimal(amount);
			if (value.compareTo(BigDecimal.ZERO) <= 0) {
				throw new InvalidCallbackException("Amount must be greater than zero.");
			}
			return value;
		} catch (NumberFormatException ex) {
			throw new InvalidCallbackException("Amount is invalid.");
		}
	}

}
