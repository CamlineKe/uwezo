package ke.uwezo.backend.overview;

public enum Period {
	DAY("day"),
	WEEK("week"),
	MONTH("month");

	private final String code;

	Period(String code) {
		this.code = code;
	}

	public String code() {
		return code;
	}

	public static Period parse(String value) {
		if (value == null) {
			throw new InvalidPeriodException();
		}
		for (Period period : values()) {
			if (period.code.equals(value)) {
				return period;
			}
		}
		throw new InvalidPeriodException();
	}

}
