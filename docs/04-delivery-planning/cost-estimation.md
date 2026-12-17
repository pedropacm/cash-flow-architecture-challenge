# Estimativa comparativa AWS e Google Cloud

Consulta em **16/12/2026 BRT**, em **USD**, preços públicos on-demand para São Paulo, AWS `sa-east-1` e Google Cloud `southamerica-east1`. Consideram-se 730 h/mês, sem créditos, descontos comerciais ou fidelidade. A anualização usa 12 meses ao valor de referência, antes de impostos. Os encargos nativos embutidos no produto, como o armazenamento de backup incluído no RDS, são distinguidos das franquias promocionais. [Disponibilidade Fargate](https://docs.aws.amazon.com/AmazonECS/latest/developerguide/AWS_Fargate-Regions.html), [RDS](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/Concepts.RegionsAndAvailabilityZones.html), [Cloud Run](https://cloud.google.com/run/pricing), [Cloud SQL](https://docs.cloud.google.com/sql/docs/postgres/region-availability-overview).

## Cenários e dimensionamento

**Demonstração.** O Compose roda em equipamento local. O custo incremental contratado na AWS ou no Google Cloud é **USD 0/mês e USD 0/ano** para esse cenário. Permanecem custos de equipamento, energia, operação, CI e eventual assinatura Docker Desktop conforme a organização. Referência de medição local: WSL2 com 10 CPUs e 7,76 GiB disponíveis à engine. [Quick Start](../../README.md#quick-start), [ambiente M12](../06-validation/evidence/m12/environment.txt).

**Produção proposta.** Os requisitos do desafio são pico de 50 req/s para o Consolidado, no máximo 5% de perdas no cenário definido e independência de Lançamentos. Os demais números abaixo são hipóteses para estimar custo. Os testes locais não dimensionam produção. [Requisitos](../02-requirements/requirements.md), [deployment](../03-target-architecture/deployment-architecture.md).

| Premissa estimada | Base comum às duas nuvens |
|---|---|
| Computação | Dois serviços backend e um frontend Angular servido como arquivos estáticos por Nginx. 2 réplicas mínimas por componente, cada uma com 1 vCPU e 2 GiB. A JVM recebe margem para processo, GC e conexões. O frontend serve a mesma origem no balanceador. |
| Dados | 10 mil lançamentos/dia como referência inicial, com crescimento de volume de 20% ao ano. A 2 KiB por lançamento incluindo índices, cerca de 7 GiB incrementais no primeiro ano (3,65 milhões de linhas), além de WAL, outros registros e folga. Um saldo por dia e calendários são pequenos nesta estimativa. Medir tamanho e padrão real de I/O. |
| Persistência HA | Dois deployments PostgreSQL 17 em suporte padrão, cada um com primário 2 vCPU/8 GiB e standby em outra zona. 50 GiB SSD por banco, 100 GiB lógicos no total e desempenho base do disco. A cobrança HA já representa a redundância. Cerca de 60 GiB médios de backups incrementais, 35 dias de backups diários e PITR de 7 dias. Retenção de histórico financeiro a definir. |
| Tráfego | 5 milhões de requisições/mês na borda, 100 GiB de saída, 20 GiB de entrada e 20 GiB interzona faturáveis estimados. No pico, 50 req/s no Consolidado em janelas curtas. Se fosse contínuo por 730 h, seriam 131,4 milhões só nessa rota. Prever objetos de resposta maiores em períodos extensos. |
| Operação e segurança | 10 GiB/mês de logs por ambiente, incluindo WAF, por 30 dias. 40 séries de métricas a cada minuto, 10 condições de alerta e até 5 regras WAF com políticas básicas, sem planos premium. 8 segredos ativos, 2 chaves de criptografia gerenciadas, 10 mil operações mensais de cada categoria e 10 GiB de imagens no registry. |

## Estimativa mensal

As unidades de catálogo GB/GiB foram tratadas como equivalentes para o orçamento arredondado. Os valores anuais usam a soma mensal antes do arredondamento. Onde há franquias permanentes de consumo, as tarifas marginais de tabela foram aplicadas ao volume inteiro para uma estimativa conservadora. O custo pode cair conforme o uso faturável.

| Item | AWS · quantidade × tarifa USD | AWS/mês | Google Cloud · quantidade × tarifa USD | GCP/mês |
|---|---|---:|---|---:|
| Backends | Fargate Linux x86, 4 × 730 × (0,0696/vCPU-h + 2 × 0,0076/GiB-h) | 247,62 | Cloud Run por instância, 4 × 730 × 3.600 × (0,0000216/vCPU-s + 2 × 0,0000024/GiB-s) | 277,52 |
| Frontend | Fargate, 2 × 730 × a mesma tarifa da réplica | 123,81 | Cloud Run por instância, 2 × 730 × 3.600 × a mesma tarifa da réplica | 138,76 |
| SQL HA | RDS PostgreSQL db.m6g.large Multi-AZ, 2 × 730 × 0,416/instância-h | 607,36 | Cloud SQL Enterprise general purpose, 2 × 730 × (2 × 0,1239/vCPU-h + 8 × 0,021/GiB-h HA) | 607,07 |
| SSD HA | RDS gp3, 100 × 0,438/GB-mês | 43,80 | Cloud SQL SSD HA, 100 × 0,51/GiB-mês | 51,00 |
| Backup/PITR | Até 100 GB incluídos no orçamento para os bancos ativos. Excedente a 0,095/GB-mês | 0,00 | Backups usados 60 × 0,12/GiB-mês | 7,20 |
| Balanceamento | ALB, 730 × (0,034/h + 0,25 × 0,011/LCU-h). LCU média assumida | 26,83 | Application Load Balancer externo regional, 730 × 0,038/h + 120 × 0,012/GiB | 29,18 |
| NAT e IPv4 | 2 NATs × 730 × 0,093/h + 20 GB × 0,093/GB + 4 IPv4 × 730 × 0,005/h (2 NAT, 2 ALB) | 152,24 | Direct VPC egress e Private Google Access, sem Cloud NAT no cenário. IP público associado à forwarding rule incluído | 0,00 |
| Tráfego | 100 × 0,15/GB para internet + 20 × 0,01/GB interzona | 15,20 | Premium Tier para Brasil 100 × 0,19/GiB + provisão interzona 20 × 0,01/GiB | 19,20 |
| WAF | AWS WAF, 1 ACL × 5 + 5 regras × 1 + 5 milhões × 0,60/milhão | 13,00 | Cloud Armor Standard regional, 1 política × 5 + 5 regras × 1 + 5 milhões × (0,60 + 0,75)/milhão, considerando avaliação gerenciada em todas | 16,75 |
| Logs | CloudWatch, 10 × (0,90 ingestão + 0,0408 retenção)/GB | 9,41 | Cloud Logging, 10 × 0,50/GiB, retenção até 30 dias | 5,00 |
| Métricas e alarmes | CloudWatch, 40 × 0,30/métrica-mês + 10 × 0,135/alarme-mês | 13,35 | Managed Service for Prometheus, 1,752 milhão de amostras × 0,06/milhão. Alerting sem tarifa na data-base | 0,11 |
| Segredos | Secrets Manager, 8 × 0,40/segredo-mês + 0,05/10 mil leituras | 3,25 | Secret Manager, 8 × 0,06/versão-mês + 0,03/10 mil leituras | 0,51 |
| Chaves | KMS, 2 × 1/chave-mês + 0,03/10 mil operações | 2,03 | Cloud KMS, 2 × 0,06/versão de chave software-mês + 0,03/10 mil operações | 0,15 |
| Registry | ECR privado, 10 × 0,10/GB-mês | 1,00 | Artifact Registry, 10 × 0,10/GiB-mês | 1,00 |
| **Total mensal estimado** | | **1.258,89** | | **1.153,44** |
| **Total anualizado** | | **15.106,67** | | **13.841,26** |

Fontes oficiais consultadas na data-base:

- AWS, catálogos regionais [ECS/Fargate](https://pricing.us-east-1.amazonaws.com/offers/v1.0/aws/AmazonECS/current/sa-east-1/index.json), [RDS](https://pricing.us-east-1.amazonaws.com/offers/v1.0/aws/AmazonRDS/current/sa-east-1/index.json) e [ALB](https://pricing.us-east-1.amazonaws.com/offers/v1.0/aws/AWSELB/current/sa-east-1/index.json). [Backup incluído](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/USER_WorkingWithAutomatedBackups.html).
- AWS, [EC2/NAT](https://pricing.us-east-1.amazonaws.com/offers/v1.0/aws/AmazonEC2/current/sa-east-1/index.json), [VPC/IP](https://pricing.us-east-1.amazonaws.com/offers/v1.0/aws/AmazonVPC/current/sa-east-1/index.json), [tráfego](https://pricing.us-east-1.amazonaws.com/offers/v1.0/aws/AWSDataTransfer/current/sa-east-1/index.json), [WAF](https://aws.amazon.com/waf/pricing/).
- AWS, [CloudWatch](https://pricing.us-east-1.amazonaws.com/offers/v1.0/aws/AmazonCloudWatch/current/sa-east-1/index.json), [Secrets Manager](https://pricing.us-east-1.amazonaws.com/offers/v1.0/aws/AWSSecretsManager/current/sa-east-1/index.json), [KMS](https://pricing.us-east-1.amazonaws.com/offers/v1.0/aws/awskms/current/sa-east-1/index.json), [ECR](https://pricing.us-east-1.amazonaws.com/offers/v1.0/aws/AmazonECR/current/sa-east-1/index.json).
- Google Cloud, seletores de São Paulo em [Cloud Run](https://cloud.google.com/run/pricing), [Cloud SQL](https://cloud.google.com/sql/pricing?authuser=0), [rede e balanceamento](https://cloud.google.com/vpc/network-pricing) e tarifário [Cloud Armor](https://cloud.google.com/armor/pricing).
- Google Cloud, [Observability](https://cloud.google.com/products/observability/pricing), [Secret Manager](https://cloud.google.com/secret-manager/pricing), [Cloud KMS](https://cloud.google.com/kms/pricing) e [Artifact Registry](https://cloud.google.com/artifact-registry/pricing).

## Licenciamento, sensibilidade e recomendação

Considera-se distribuição OpenJDK/Temurin, PostgreSQL, Angular, Spring e Nginx open source e serviços gerenciados das tabelas, sem licença comercial adicional selecionada. O custo de operação continua incluindo infraestrutura e trabalho de manutenção. Suporte comercial, suporte estendido do banco, retenção regulatória, registro de domínio, sondas sintéticas, cópias inter-regionais, impostos e equipe ficam fora do total. Se contratados, usar `custo do plano + uso × tarifa` do provedor. API Gateway/Apigee e CDN não integram a referência. [Segurança produtiva](../07-operations-and-security/production-security.md).

- **Capacidade:** duas bases HA são o maior custo. Para réplicas adicionais, multiplicar horas adicionais pela tarifa de vCPU/memória da réplica. Validar a capacidade de uma réplica sobrevivente e ajustar antes de assumir o pico.
- **Rede:** medir LCU por hora pelo maior componente entre conexões, bytes e regras aplicáveis. A quantidade de IPv4 do ALB, o tráfego NAT e a transferência interzona variam. AWS pode trocar NAT por endpoints privados, considerando custo de endpoint por zona, volume e serviços necessários. No Google Cloud, se surgir saída pública via Direct VPC egress, somar Cloud NAT por hora, processamento por GiB e IPv4.
- **Dados e operação:** backups cobrados = volume faturável × tarifa. Recalcular armazenamento, IOPS e logs com dados reais, após ensaio de recuperação e em caso de retenção maior. A AWS anuncia alteração de preços do WAF em 01/02/2027. O Google Cloud anuncia cobrança de alertas a partir de 01/09/2027, sujeita à efetivação. Recalcular a projeção para as datas de uso. [AWS WAF](https://aws.amazon.com/waf/pricing/), [Cloud Monitoring](https://cloud.google.com/products/observability/pricing#pricing_for_alerting).

Priorizar **Google Cloud para a primeira prova controlada após remediação**, pelo menor custo estimado neste cenário e operação de rede sem NAT por zona. Validar posicionamento regional, comunicação privada e comportamento do scheduler com CPU contínua e troca de instâncias. A AWS permite controle explícito do placement das tarefas por zona e é alternativa coerente se houver plataforma AWS estabelecida ou se a prova exigir esse controle. A escolha definitiva depende das medições, das restrições corporativas e do gate estrito. [ADR-015](../08-architecture-governance/decisions/015-temporary-local-demo-vulnerability-acceptance.md).
