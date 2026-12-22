# user-settings-service-api

![Version: 0.0.1](https://img.shields.io/badge/Version-0.0.1-informational?style=flat-square) ![Type: application](https://img.shields.io/badge/Type-application-informational?style=flat-square) ![AppVersion: 0.0.1](https://img.shields.io/badge/AppVersion-0.0.1-informational?style=flat-square)

Helm chart for Java application/service deploying

**Homepage:** <https://github.com/epam/dsdp-user-settings-service-api>

## Maintainers

| Name | Email | Url |
| ---- | ------ | --- |
| DEV Team |  |  |

## Source Code

* <https://github.com/epam/dsdp-user-settings-service-api>

## Values

| Key | Type | Default | Description |
|-----|------|---------|-------------|
| affinity | object | `{}` |  |
| automountServiceAccountToken | bool | `true` |  |
| autoscaling.hpa.enabled | bool | `false` |  |
| autoscaling.hpa.maxReplicas | int | `3` |  |
| autoscaling.hpa.minReplicas | int | `1` |  |
| certificate.issuerName | string | `""` |  |
| certificate.kafka.enabled | bool | `false` |  |
| certificate.postgres.enabled | bool | `false` |  |
| certificate.sentinel.enabled | bool | `false` |  |
| clusterName | string | `""` |  |
| config.audit.kafka.schemaRegistryUrl | string | `""` |  |
| config.data-platform.datasource.connectionTimeout | int | `30000` |  |
| config.data-platform.datasource.maxPoolSize | int | `10` |  |
| config.form-submission-validation.url | string | `"http://form-submission-validation:8080"` |  |
| config.logging.aspect.enabled | bool | `false` |  |
| config.server.max-http-request-header-size | string | `"32KB"` |  |
| config.spring.cloud.openfeign.client.config.default.connectTimeout | int | `5000` |  |
| config.spring.cloud.openfeign.client.config.default.readTimeout | int | `30000` |  |
| config.spring.cloud.openfeign.httpclient.hc5.enabled | bool | `true` |  |
| config.spring.cloud.openfeign.httpclient.maxConnections | int | `200` |  |
| config.spring.cloud.openfeign.httpclient.maxConnectionsPerRoute | int | `50` |  |
| config.tracing.samplingProbability | float | `0.1` |  |
| container.extraEnvVars | string | `""` |  |
| container.extraVolumeMounts | string | `""` |  |
| container.extraVolumes | string | `""` |  |
| container.livenessProbe | string | `"httpGet:\n  path: /actuator/health/liveness\n  port: {{ .Values.container.port }}\n  httpHeaders:\n    - name: X-B3-Sampled\n      value: \"0\"\nfailureThreshold: 1\ninitialDelaySeconds: 180\nperiodSeconds: 20\nsuccessThreshold: 1\ntimeoutSeconds: 5\n"` |  |
| container.port | int | `8080` |  |
| container.readinessProbe | string | `"httpGet:\n  path: /actuator/health/readiness\n  port: {{ .Values.container.port }}\n  httpHeaders:\n    - name: X-B3-Sampled\n      value: \"0\"\nfailureThreshold: 30\ninitialDelaySeconds: 50\nperiodSeconds: 10\nsuccessThreshold: 1\ntimeoutSeconds: 1\n"` |  |
| container.resources.limits | object | `{}` |  |
| container.resources.requests | object | `{}` |  |
| container.securityContext.runAsUser | int | `1001` |  |
| container.startupProbe | string | `""` |  |
| dnsPolicy | string | `"ClusterFirst"` |  |
| extraInitContainers | string | `""` |  |
| extraObjects | object | `{}` |  |
| extraTrafficExcludeOutboundPorts | string | `""` |  |
| global.deploymentMode | string | `nil` |  |
| global.deploymentStrategy | string | `"Recreate"` |  |
| global.drdp.enabled | bool | `false` |  |
| global.imagePullSecrets | list | `[]` |  |
| global.imageRegistry | string | `nil` |  |
| global.language | string | `"en"` |  |
| image.digest | string | `""` |  |
| image.pullPolicy | string | `"IfNotPresent"` |  |
| image.pullSecrets[0] | string | `"regcred"` |  |
| image.repository | string | `"user-settings-service-api"` |  |
| image.tag | string | `"latest"` |  |
| istio.sidecar.enabled | bool | `true` |  |
| istio.sidecar.requestsLimitsEnabled | bool | `true` |  |
| istio.sidecar.resources.limits | object | `{}` |  |
| istio.sidecar.resources.requests | object | `{}` |  |
| jaegerTracing.enabled | bool | `false` |  |
| kafka.bootstrapServers | string | `""` |  |
| kafka.clusterName | string | `"kafka-cluster"` |  |
| kafka.numPartitions | int | `15` |  |
| kafka.replicationFactor | int | `1` |  |
| kafka.schemaRegistrySecretName | string | `""` |  |
| kafka.secretName | string | `""` |  |
| kafka.ssl.enabled | bool | `true` |  |
| kafka.sslCertType | string | `"PEM"` |  |
| keycloak.certificatesEndpoint | string | `"/protocol/openid-connect/certs"` |  |
| keycloak.realms.citizen-portal | string | `"citizen-portal"` |  |
| keycloak.realms.officerPortal | string | `"officer-portal"` |  |
| keycloak.url | string | `""` |  |
| lifecycleHooks | object | `{}` |  |
| logLevel | string | `"info"` |  |
| nameOverride | string | `""` |  |
| networkPolicy.enabled | bool | `true` |  |
| networkPolicy.extraIngressFrom | list | `[]` |  |
| networkPolicy.ingressFrom[0].podSelector.matchLabels."app.kubernetes.io/name" | string | `"ddm-notification-service"` |  |
| networkPolicy.ingressFrom[1].podSelector.matchLabels."app.kubernetes.io/name" | string | `"support-service"` |  |
| networkPolicy.ingressFrom[2].podSelector.matchLabels."app.kubernetes.io/name" | string | `"kong"` |  |
| networkPolicy.ingressFrom[3].podSelector.matchLabels."app.kubernetes.io/name" | string | `"bpms"` |  |
| nodeSelector | object | `{}` |  |
| otelExporter.endpoint | string | `"http://jaeger-collector.opentelemetry-operator:4318/v1/traces"` |  |
| platform.security.csrf.enabled | bool | `true` |  |
| podAnnotations | object | `{}` |  |
| podSecurityContext.fsGroup | int | `1000` |  |
| podSecurityContext.runAsGroup | int | `1000` |  |
| podSecurityContext.runAsNonRoot | bool | `true` |  |
| podSecurityContext.runAsUser | int | `1000` |  |
| postgres.appSecretName | string | `"postgresql-app-secrets"` |  |
| postgres.database | string | `"settings"` |  |
| postgres.databaseOverwrite | string | `""` |  |
| postgres.host | string | `""` |  |
| postgres.integrationSecretName | string | `"postgresql-connection-details"` |  |
| postgres.port | string | `""` |  |
| postgres.ssl.caFile | string | `"cacert"` |  |
| postgres.ssl.certFile | string | `"cert"` |  |
| postgres.ssl.defaultMode | int | `288` |  |
| postgres.ssl.enabled | bool | `false` |  |
| postgres.ssl.keyFile | string | `"key_der"` |  |
| postgres.ssl.mountPath | string | `"/etc/x509/pg"` |  |
| replicas | int | `1` |  |
| schedulerName | string | `"default-scheduler"` |  |
| sentinel.aclSecretSuffix | string | `"redis-acl-auth"` |  |
| sentinel.host | string | `""` |  |
| sentinel.port | string | `""` |  |
| sentinel.secretName | string | `"redis-ssl-auth"` |  |
| sentinel.ssl.enabled | bool | `true` |  |
| sentinel.ssl.verifyMode | string | `"CA"` |  |
| service.nodePort | string | `""` |  |
| service.port | int | `8080` |  |
| service.type | string | `"ClusterIP"` |  |
| serviceAccount.create | bool | `true` |  |
| serviceAccount.name | string | `"user-settings-service-api"` |  |
| serviceMonitor.enabled | bool | `false` |  |
| serviceMonitor.interval | string | `"15s"` |  |
| serviceMonitor.kiali.enabled | bool | `false` |  |
| serviceMonitor.kiali.interval | string | `"15s"` |  |
| serviceMonitor.kiali.port | int | `15090` |  |
| serviceMonitor.kiali.scrapePath | string | `"/stats/prometheus"` |  |
| serviceMonitor.scrapePath | string | `"/actuator/prometheus"` |  |
| terminationGracePeriodSeconds | int | `30` |  |
| tolerations | object | `{}` |  |
| trustedSystem.allowedClient | string | `"realm-admin"` |  |
| verification.otp.maxAttempts | int | `5` |  |
| verification.otp.rateLimit.capacity | int | `5` |  |
| verification.otp.rateLimit.refillDurationMinutes | int | `1` |  |
| verification.otp.rateLimit.refillTokens | int | `5` |  |
| verification.otp.timeToLive | int | `300` |  |