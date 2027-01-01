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

@Service
public class AccessService {

	private final OwnerRepository ownerRepository;
	private final PasswordEncoder passwordEncoder;
	private final SecurityContextRepository securityContextRepository;

	public AccessService(
			OwnerRepository ownerRepository,
			PasswordEncoder passwordEncoder,
			SecurityContextRepository securityContextRepository) {
		this.ownerRepository = ownerRepository;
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
		startSession(owner, request, response);
		return sessionResponse(owner, csrfToken);
	}

	public SessionResponse login(
			String email,
			String password,
			String csrfToken,
			HttpServletRequest request,
			HttpServletResponse response) {
		OwnerRecord owner = ownerRepository.findByEmail(email)
			.filter(record -> passwordEncoder.matches(password, record.passwordHash()))
			.orElseThrow(InvalidCredentialsException::new);
		startSession(owner, request, response);
		return sessionResponse(owner, csrfToken);
	}

	public void logout(HttpServletRequest request) {
		SecurityContextHolder.clearContext();
		var session = request.getSession(false);
		if (session != null) {
			session.invalidate();
		}
	}

	public SessionResponse currentSession(String csrfToken) {
		OwnerPrincipal principal = currentPrincipal();
		return new SessionResponse(principal.ownerId().toString(), principal.role(), csrfToken);
	}

	public static OwnerPrincipal currentPrincipal() {
		Object principal = SecurityContextHolder.getContext().getAuthentication().getPrincipal();
		if (principal instanceof OwnerPrincipal ownerPrincipal) {
			return ownerPrincipal;
		}
		throw new InvalidCredentialsException();
	}

	private void startSession(OwnerRecord owner, HttpServletRequest request, HttpServletResponse response) {
		OwnerPrincipal principal = new OwnerPrincipal(owner.id(), owner.email(), owner.role());
		UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
			principal,
			null,
			List.of(new SimpleGrantedAuthority("ROLE_" + owner.role()))
		);
		SecurityContext context = SecurityContextHolder.createEmptyContext();
		context.setAuthentication(authentication);
		SecurityContextHolder.setContext(context);
		securityContextRepository.saveContext(context, request, response);
	}

	private static SessionResponse sessionResponse(OwnerRecord owner, String csrfToken) {
		return new SessionResponse(owner.id().toString(), owner.role(), csrfToken);
	}

}
