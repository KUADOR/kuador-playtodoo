-- Identity and access (ADR-017, D23; PLATODO-140): capability to administer the location catalog from the
-- backoffice. Always granted to the SUPER_ADMIN; delegable to operators and disabled until the SUPER_ADMIN enables it.

INSERT INTO platform_capability (key, description, delegable) VALUES
    ('LOCATION_CATALOG_MANAGE', 'Add, rename, deactivate and reactivate the cities and zones of the location catalog.',
     true);

INSERT INTO operator_capability (capability_key) VALUES ('LOCATION_CATALOG_MANAGE');
