-- ============================================================================
-- Almoxaf — Dados de exemplo (seed) para desenvolvimento/testes
-- ============================================================================

-- ----------------------------------------------------------------------------
-- Administradores (apenas 1 Admin mestre; novos usuários são perfil COMUM)
-- ----------------------------------------------------------------------------
-- senha: "123456" (só para desenvolvimento/teste!). Gerado com
-- PBKDF2WithHmacSHA256, 210.000 iterações — mesmo algoritmo do
-- util/PasswordHasher.java da API. Formato: {iterações}:{salt}:{hash}
-- "usuario" segue o padrão nome.sobrenome gerado pelo UsernameGenerator.
-- ----------------------------------------------------------------------------
INSERT INTO administradores (nome, usuario, senha_hash, perfil) VALUES
    ('Admin Master', 'admin.master',
        '210000:IIG7FDMbq3bZY7k26awr7g==:tbWMz7/KlqOIxf+5fG3XrETWZv2jSIVc1xER73KnzuM=', 'ADMIN');

-- ----------------------------------------------------------------------------
-- Usuários (pessoas que podem estar de posse de um equipamento — não logam)
-- ----------------------------------------------------------------------------
INSERT INTO usuarios (nome, identificador, projeto) VALUES
    ('Ana Beatriz Costa',   'ana.costa', 'Projeto Orion'),
    ('Carlos Mendes',       'carlos.mendes', 'Projeto Orion'),
    ('Marina Ferreira',     'marina.ferreira', 'Projeto Atlas'),
    ('João Silva',          'joao.silva', 'Projeto Atlas'),
    ('Beatriz Nunes',       'beatriz.nunes', 'Projeto Orion');

-- ----------------------------------------------------------------------------
-- Equipamentos (tipo 'equipamento' — itens únicos, controlados por código)
-- ----------------------------------------------------------------------------
INSERT INTO equipamentos (nome, codigo, marca, categoria, descricao, tipo) VALUES
    ('Notebook Dell Latitude 5520', 'PAT-00812', 'Dell', 'Notebook',
        'i7 11ª geração, 16GB RAM, SSD 512GB', 'equipamento'),
    ('Notebook Dell Latitude 5520', 'PAT-00813', 'Dell', 'Notebook',
        'i7 11ª geração, 16GB RAM, SSD 512GB', 'equipamento'),
    ('Notebook Dell Latitude 5520', 'PAT-00814', 'Dell', 'Notebook',
        'i7 11ª geração, 16GB RAM, SSD 512GB', 'equipamento'),
    ('Switch Cisco SG350-10',       'PAT-00734', 'Cisco', 'Rede',
        '10 portas gigabit gerenciável', 'equipamento'),
    ('Monitor LG 27" IPS',          'PAT-00691', 'LG', 'Monitor',
        'Full HD, entrada HDMI e DisplayPort', 'equipamento'),
    ('Monitor LG 27" IPS',          'PAT-00692', 'LG', 'Monitor',
        'Full HD, entrada HDMI e DisplayPort', 'equipamento'),
    ('Teclado Logitech K120',       'PAT-00501', 'Logitech', 'Periférico',
        'ABNT2, com fio USB', 'equipamento');

-- ----------------------------------------------------------------------------
-- Itens de almoxarifado (tipo 'almoxarifado' — controlados por quantidade)
-- ----------------------------------------------------------------------------
INSERT INTO equipamentos (nome, codigo, marca, categoria, descricao, tipo, quantidade) VALUES
    ('Cabo de rede Cat6 (2m)',   'ALM-00001', 'Furukawa', 'Cabo',
        'Cabo de rede Cat6 azul, conectorizado', 'almoxarifado', 42),
    ('Parafuso M3 para rack',    'ALM-00002', 'Genérico', 'Fixação',
        'Pacote com 100 unidades cada', 'almoxarifado', 8),
    ('Mouse óptico USB',         'ALM-00003', 'Logitech', 'Periférico',
        'Mouse básico com fio', 'almoxarifado', 15);

-- ----------------------------------------------------------------------------
-- Alocações (só para itens tipo 'equipamento')
-- (algumas ativas — data_fim NULL — e uma já finalizada, para ter histórico)
-- ----------------------------------------------------------------------------

-- PAT-00812 -> Ana Beatriz Costa (ativa)
INSERT INTO alocacoes (equipamento_id, usuario_id, data_inicio, data_fim)
SELECT e.id, u.id, now() - interval '30 days', NULL
FROM equipamentos e, usuarios u
WHERE e.codigo = 'PAT-00812' AND u.identificador = 'ana.costa';

-- PAT-00734 -> Carlos Mendes (ativa)
INSERT INTO alocacoes (equipamento_id, usuario_id, data_inicio, data_fim)
SELECT e.id, u.id, now() - interval '15 days', NULL
FROM equipamentos e, usuarios u
WHERE e.codigo = 'PAT-00734' AND u.identificador = 'carlos.mendes';

-- PAT-00691 -> Marina Ferreira (ativa)
INSERT INTO alocacoes (equipamento_id, usuario_id, data_inicio, data_fim)
SELECT e.id, u.id, now() - interval '7 days', NULL
FROM equipamentos e, usuarios u
WHERE e.codigo = 'PAT-00691' AND u.identificador = 'marina.ferreira';

-- PAT-00813 -> João Silva (ativa)
INSERT INTO alocacoes (equipamento_id, usuario_id, data_inicio, data_fim)
SELECT e.id, u.id, now() - interval '3 days', NULL
FROM equipamentos e, usuarios u
WHERE e.codigo = 'PAT-00813' AND u.identificador = 'joao.silva';

-- PAT-00501 -> devolvido (histórico, já finalizado) -> hoje está disponível
INSERT INTO alocacoes (equipamento_id, usuario_id, data_inicio, data_fim)
SELECT e.id, u.id, now() - interval '60 days', now() - interval '45 days'
FROM equipamentos e, usuarios u
WHERE e.codigo = 'PAT-00501' AND u.identificador = 'beatriz.nunes';

-- PAT-00814 e PAT-00692 ficam disponíveis (sem nenhuma alocação)
