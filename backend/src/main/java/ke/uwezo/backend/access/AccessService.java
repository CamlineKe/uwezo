package ke.uwezo.backend.access;

import java.util.List;
import java.util.UUID;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Service;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import ke.uwezo.backend.access.AuthRequests.SessionResponse;
import ke.uwezo.backend.access.InstitutionAccountRepository.InstitutionAccountRecord;

@Service
public class AccessService {

	private final OwnerRepository ownerRepository;
	private final InstitutionAccountRepository institutionAccountRepository;
	private final PasswordEncoder passwordEncoder;
	private final SecurityContextRepository securityContextRepository;

	public AccessService(
			OwnerRepository ownerRepository,
			InstitutionAccountRepository institutionAccountRepository,
			PasswordEncoder passwordEncoder,
			SecurityContextRepository securityContextRepository) {
		this.ownerRepository = ownerRepository;
		this.institutionAccountRepository = institutionAccountRepository;
		this.passwordEncoder = passwordEncoder;
		this.securityContextRepository = securityContextRepository;
	}

	public SessionResponse register(
			String email,
			String password,
			String csrfToken,
			HttpServletRequest request,
			HttpServletResponse response) {
		OwnerRecord owner = ownerRepository.insert(UUID.randomUUID(), email, passwordEncoder.encode(password));
		OwnerPrincipal principal = OwnerPrincipal.forOwner(owner.id(), owner.email());
		startSession(principal, request, response);
		return sessionResponse(principal, csrfToken);
	}

	public SessionResponse login(
			String email,
			String password,
			String csrfToken,
			HttpServletRequest request,
			HttpServletResponse response) {
		var ownerMatch = ownerRepository.findByEmail(email);
		if (ownerMatch.isPresent()) {
			OwnerRecord owner = ownerMatch.get();
			if (!passwordEncoder.matches(password, owner.passwordHash())) {
				throw new InvalidCredentialsException();
			}
			OwnerPrincipal principal = OwnerPrincipal.forOwner(owner.id(), owner.email());
			startSession(principal, request, response);
			return sessionResponse(principal, csrfToken);
		}
		InstitutionAccountRecord institution = institutionAccountRepository.findByEmail(email)
			.filter(record -> passwordEncoder.matches(password, record.passwordHash()))
			.orElseThrow(InvalidCredentialsException::new);
		OwnerPrincipal principal = OwnerPrincipal.forInstitution(institution.institutionId(), institution.email());
		startSession(principal, request, response);
		return sessionResponse(principal, csrfToken);
	}

	public void logout(HttpServletRequest request) {
		SecurityContextHolder.clearContext();
		var session = request.getSession(false);
		if (session != null) {
			session.invalidate();
		}
	}

	public SessionResponse currentSession(String csrfToken) {
		return sessionResponse(currentPrincipal(), csrfToken);
	}

	public static OwnerPrincipal currentPrincipal() {
		Object principal = SecurityContextHolder.getContext().getAuthentication().getPrincipal();
		if (principal instanceof OwnerPrincipal ownerPrincipal) {
			return ownerPrincipal;
		}
		throw new InvalidCredentialsException();
	}

	private void startSession(OwnerPrincipal principal, HttpServletRequest request, HttpServletResponse response) {
		UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
			principal,
			null,
			List.of(new SimpleGrantedAuthority("ROLE_" + principal.role()))
		);
		SecurityContext context = SecurityContextHolder.createEmptyContext();
		context.setAuthentication(authentication);
		SecurityContextHolder.setContext(context);
		securityContextRepository.saveContext(context, request, response);
	}

	private static SessionResponse sessionResponse(OwnerPrincipal principal, String csrfToken) {
		String ownerId = principal.ownerId() != null ? principal.ownerId().toString() : null;
		String institutionId = principal.institutionId() != null ? principal.institutionId().toString() : null;
		return new SessionResponse(ownerId, institutionId, principal.role(), csrfToken);
	}

}
