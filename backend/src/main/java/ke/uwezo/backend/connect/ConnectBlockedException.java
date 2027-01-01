package ke.uwezo.backend.connect;

import java.util.List;

import ke.uwezo.backend.api.ProblemWriter.FieldError;

public class ConnectBlockedException extends RuntimeException {

	private final List<FieldError> errors;

	public ConnectBlockedException(List<FieldError> errors) {
		this.errors = List.copyOf(errors);
	}

	public List<FieldError> errors() {
		return errors;
	}

}
