package ke.uwezo.backend.access;

import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class InstitutionAccountSeeder implements ApplicationRunner {

	private final InstitutionAccountRepository institutionAccountRepository;
	private final PasswordEncoder passwordEncoder;
	private final String email;
	private final String password;
	private final String institutionCode;

	public InstitutionAccountSeeder(
			InstitutionAccountRepository institutionAccountRepository,
			PasswordEncoder passwordEncoder,
			@Value("${SANDBOX_INSTITUTION_EMAIL:}") String email,
			@Value("${SANDBOX_INSTITUTION_PASSWORD:}") String password,
			@Value("${SANDBOX_INSTITUTION_CODE:SANDBOX_BANK}") String institutionCode) {
		this.institutionAccountRepository = institutionAccountRepository;
		this.passwordEncoder = passwordEncoder;
		this.email = email;
		this.password = password;
		this.institutionCode = institutionCode;
	}

	@Override
	public void run(ApplicationArguments args) {
		seedIfConfigured(email, password, institutionCode);
	}

	void seedIfConfigured(String accountEmail, String accountPassword, String code) {
		if (accountEmail == null || accountEmail.isBlank() || accountPassword == null || accountPassword.isBlank()) {
			return;
		}
		UUID institutionId = institutionAccountRepository.findInstitutionIdByCode(code)
			.orElseThrow(() -> new IllegalStateException("Unknown sandbox institution code: " + code));
		institutionAccountRepository.upsertByEmail(
			UUID.randomUUID(),
			accountEmail.trim(),
			passwordEncoder.encode(accountPassword),
			institutionId
		);
	}

}
