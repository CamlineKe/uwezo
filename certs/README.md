# Local TLS certificates

Generate the localhost certificate and key from the repository root.
Do not commit the certificate or the key.

```bash
mkcert -cert-file certs/localhost.pem -key-file certs/localhost-key.pem localhost 127.0.0.1 ::1
```
