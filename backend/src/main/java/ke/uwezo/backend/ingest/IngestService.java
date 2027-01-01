package ke.uwezo.backend.ingest;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import jakarta.annotation.PreDestroy;
import ke.uwezo.backend.ingest.IngestRepository.ConnectionRow;
import ke.uwezo.backend.ingest.IngestRepository.InsertResult;

@Service
public class IngestService {

	private final IngestRepository ingestRepository;
	private final List<ProviderCallbackPort> adapters;
	private final Duration wait;
	private final ExecutorService executor = Executors.newCachedThreadPool();

	public IngestService(
			IngestRepository ingestRepository,
			List<ProviderCallbackPort> adapters,
			@Value("${uwezo.ingest.wait:5s}") Duration wait) {
		this.ingestRepository = ingestRepository;
		this.adapters = adapters;
		this.wait = wait;
	}

	public InsertResult ingest(String expectedProvider, ProviderCallbackCommand command) {
		ConnectionRow connection = ingestRepository
			.findConnection(command.connectionId())
			.orElseThrow(IngestConnectionNotFoundException::new);
		if ("Disconnected".equals(connection.status())) {
			throw new IngestConnectionNotFoundException();
		}
		if (!expectedProvider.equals(connection.providerCode())) {
			throw new IngestBlockedException("Provider connection does not match this callback route.");
		}
		ProviderCallbackPort adapter = adapters.stream()
			.filter(port -> port.supports(connection.providerCode()))
			.findFirst()
			.orElseThrow(() -> new IngestBlockedException("No ingest adapter exists for this provider."));
		TranslatedCallback translated = translateWithinWait(adapter, command, connection);
		InsertResult result = ingestRepository.insertOrReturn(connection.businessId(), translated);
		if ("Stale".equals(connection.status())) {
			ingestRepository.markConnected(connection.id());
		}
		return result;
	}

	private TranslatedCallback translateWithinWait(
			ProviderCallbackPort adapter,
			ProviderCallbackCommand command,
			ConnectionRow connection) {
		Future<TranslatedCallback> future = executor.submit(() -> adapter.translate(command));
		try {
			return future.get(wait.toMillis(), TimeUnit.MILLISECONDS);
		} catch (TimeoutException ex) {
			future.cancel(true);
			ingestRepository.markStale(connection.id());
			throw new ProviderStaleException();
		} catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			future.cancel(true);
			ingestRepository.markStale(connection.id());
			throw new ProviderStaleException();
		} catch (ExecutionException ex) {
			Throwable cause = ex.getCause();
			if (cause instanceof RuntimeException runtime) {
				throw runtime;
			}
			throw new IllegalStateException("Callback translation failed.", cause);
		}
	}

	@PreDestroy
	void shutdown() {
		executor.shutdownNow();
	}

}
