# SSO / LDAP / CAS (scaffold)

The application currently uses local JWT auth. To enable SSO:
- OIDC: configure Spring Security OAuth2 client registration (`spring.security.oauth2.client.*`) and map roles.
- SAML: add Spring Security SAML relying-party registration.
- LDAP: configure `LdapAuthenticationProvider` and user search base.
- CAS: integrate CAS client filter.

This environment did not include an identity provider; code scaffolding/config placeholders are tracked here.
