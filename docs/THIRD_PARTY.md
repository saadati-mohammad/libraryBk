
# Third-party dependencies

This project uses Spring Boot / Maven dependencies declared in `pom.xml`.
Generate a current SBOM/report in CI using:
- `./mvnw -B org.cyclonedx:cyclonedx-maven-plugin:makeAggregateBom`
- OWASP dependency-check report artifact

Review licenses before commercial distribution.
