package pe.sotomayor.creditos.security.application.service.role;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import org.springframework.security.access.AccessDeniedException;

import pe.sotomayor.creditos.security.application.dto.role.request.UpdateRoleRequest;
import pe.sotomayor.creditos.security.application.dto.role.response.RoleResponse;

import pe.sotomayor.creditos.security.application.mapper.role.RoleMapper;
import pe.sotomayor.creditos.security.domain.model.entity.Role;
import pe.sotomayor.creditos.security.domain.model.enumeration.SecurityPermission;
import pe.sotomayor.creditos.security.domain.repository.RoleRepository;

import pe.sotomayor.creditos.security.infrastructure.security.service.SecurityWriteGate;
import pe.sotomayor.creditos.security.infrastructure.security.service.SecurityWriteGate.WriteContext;

import pe.sotomayor.creditos.shared.error.ErrorCode;
import pe.sotomayor.creditos.shared.exception.ConflictException;
import pe.sotomayor.creditos.shared.exception.ResourceNotFoundException;


import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UpdateRoleServiceTest {

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private RoleMapper roleMapper;

    @Mock
    private SecurityWriteGate gate;

    @InjectMocks
    private UpdateRoleService service;

    @Test
    void shouldUpdateRoleWhenDataIsValid() throws Exception {

        /* Arrange */

        UpdateRoleRequest request = createRequest();
        Role entity = createRole();
        when(gate.beginRoleAdministration()).thenReturn(createContext());
        when(roleRepository.findByIdAndDeletedFalse(2L)).thenReturn(Optional.of(entity));
        when(roleRepository.existsByNameAndIdNot(request.name(), 2L)).thenReturn(false);
        RoleResponse expected = createResponse();
        when(roleRepository.saveAndFlush(entity)).thenReturn(entity);
        when(roleMapper.toResponse(entity)).thenReturn(expected);

        /* Act */

        RoleResponse result = service.update(2L, request);

        /* Assert */

        assertThat(result).isEqualTo(expected);

        verify(gate).beginRoleAdministration();
        verify(roleRepository).findByIdAndDeletedFalse(2L);
        verify(roleRepository).existsByNameAndIdNot(request.name(), 2L);
        verify(roleMapper).updateEntity(request, entity);
        verify(roleRepository).saveAndFlush(entity);
        verify(gate).finish();
        verify(roleMapper).toResponse(entity);
        verifyNoMoreInteractions(roleRepository, roleMapper, gate);
    }

    @Test
    void shouldStopBeforeReadingDataWhenWriteGateDeniesAccess() throws Exception {

        /* Arrange */

        UpdateRoleRequest request = createRequest();
        when(gate.beginRoleAdministration()).thenThrow(new AccessDeniedException("denied"));

        /* Act */

        Throwable thrown = catchThrowable(() -> service.update(2L, request));

        /* Assert */

        assertThat(thrown).isInstanceOf(AccessDeniedException.class);
        verify(gate).beginRoleAdministration();
        verifyNoInteractions(roleRepository, roleMapper);
        verifyNoMoreInteractions(roleRepository, roleMapper, gate);
    }

    @Test
    void shouldThrowNotFoundWhenRoleDoesNotExist() throws Exception {

        /* Arrange */

        UpdateRoleRequest request = createRequest();
        when(gate.beginRoleAdministration()).thenReturn(createContext());
        when(roleRepository.findByIdAndDeletedFalse(2L)).thenReturn(Optional.empty());

        /* Act */

        Throwable thrown = catchThrowable(() -> service.update(2L, request));

        /* Assert */

        assertThat(thrown).isInstanceOf(ResourceNotFoundException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.ROLE_NOT_FOUND);
        verify(gate).beginRoleAdministration();
        verify(roleRepository).findByIdAndDeletedFalse(2L);
        verifyNoInteractions(roleMapper);
        verifyNoMoreInteractions(roleRepository, roleMapper, gate);
    }

    @Test
    void shouldRejectDuplicateWhenNameAlreadyExists() throws Exception {

        /* Arrange */

        UpdateRoleRequest request = createRequest();
        Role entity = createRole();
        when(gate.beginRoleAdministration()).thenReturn(createContext());
        when(roleRepository.findByIdAndDeletedFalse(2L)).thenReturn(Optional.of(entity));
        when(roleRepository.existsByNameAndIdNot(request.name(), 2L)).thenReturn(true);

        /* Act */

        Throwable thrown = catchThrowable(() -> service.update(2L, request));

        /* Assert */

        assertThat(thrown).isInstanceOf(ConflictException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.ROLE_ALREADY_EXISTS);
        verify(gate).beginRoleAdministration();
        verify(roleRepository).findByIdAndDeletedFalse(2L);
        verify(roleRepository).existsByNameAndIdNot(request.name(), 2L);
        verifyNoInteractions(roleMapper);
        verifyNoMoreInteractions(roleRepository, roleMapper, gate);
    }

    @Test
    void shouldRejectMutationWhenTargetHasSuperiorPermissions() throws Exception {

        /* Arrange */

        UpdateRoleRequest request = createRequest();
        Role entity = createRole();
        when(gate.beginRoleAdministration())
                .thenReturn(new WriteContext(99L, Set.of("security:roles:write")));
        when(roleRepository.findByIdAndDeletedFalse(2L)).thenReturn(Optional.of(entity));

        /* Act */

        Throwable thrown = catchThrowable(() -> service.update(2L, request));

        /* Assert */

        assertThat(thrown).isInstanceOf(AccessDeniedException.class);
        verify(gate).beginRoleAdministration();
        verify(roleRepository).findByIdAndDeletedFalse(2L);
        verifyNoInteractions(roleMapper);
        verifyNoMoreInteractions(roleRepository, roleMapper, gate);
    }

    private Role createRole() {
        return Role.builder()
                .id(2L)
                .name("Operador")
                .description("Consulta de usuarios")
                .permissions(new HashSet<>(Set.of("security:users:read")))
                .deleted(false)
                .build();
    }

    private WriteContext createContext() {
        return new WriteContext(99L, SecurityPermission.authorities());
    }

    private RoleResponse createResponse() {
        return new RoleResponse(2L, "Operador", "Consulta de usuarios");
    }

    private UpdateRoleRequest createRequest() {
        return new UpdateRoleRequest("Analista", "Consulta");
    }

}
