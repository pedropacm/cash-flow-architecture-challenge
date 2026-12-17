# AP-002 — Eficiência computacional e movimentação de dados

## Statement

O processamento das informações deve ser realizado na camada, no componente e no momento mais adequados, considerando as responsabilidades arquiteturais, os padrões de utilização dos dados e os requisitos de qualidade da solução.

Deve-se buscar a redução da movimentação desnecessária de dados, do processamento redundante e do consumo global de recursos computacionais.

## Rationale

Maximizar a eficiência da solução através do aproveitamento adequado dos recursos tecnológicos disponíveis, reduzindo custos computacionais, utilização de memória, tráfego de rede e tempos de resposta.

Favorecer estratégias de processamento e armazenamento compatíveis com as características das operações de leitura e escrita.

## Implications

- Cada camada ou componente deve receber preferencialmente apenas as informações necessárias ao cumprimento de suas responsabilidades.
- Operações sobre dados devem aproveitar os recursos das tecnologias de persistência quando isso proporcionar benefícios relevantes e preservar os demais requisitos arquiteturais.
- Informações frequentemente consultadas devem ser avaliadas quanto à possibilidade de processamento antecipado, materialização ou otimização de seus modelos de leitura.
- A escolha do momento de processamento deve considerar os padrões de leitura e escrita, a consistência, a atualidade e o ciclo de vida das informações.
- A utilização de funcionalidades específicas de uma tecnologia é aceitável quando seus benefícios justificarem o acoplamento introduzido.
- A otimização de um componente não deve comprometer desproporcionalmente a eficiência, segurança, resiliência ou manutenibilidade da solução como um todo.
- Otimizações arquiteturalmente relevantes devem ser fundamentadas em requisitos, estimativas, padrões de utilização ou evidências técnicas.
- Os benefícios esperados devem ser avaliados considerando os custos de implementação, manutenção e operação.
