package by.magofrays.security;

import by.magofrays.entity.IdentityProvider;

interface ExternalSignIn {
    IdentityProvider provider();

    MemberPrincipal authenticate(String code);
}
