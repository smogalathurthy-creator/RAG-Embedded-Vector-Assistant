# Extra trusted CA certificates

Put PEM-encoded root CA certificates (`*.crt`) here when your network intercepts TLS
(for example Zscaler). The backend image adds them to both the OS trust store, which the
native GitHub Copilot runtime uses, and the Java trust store.

Export one on macOS:

```bash
security find-certificate -c "<Root CA name>" -p /Library/Keychains/System.keychain > certs/corp-root-ca.crt
```

Leave this folder empty on networks without TLS interception.
