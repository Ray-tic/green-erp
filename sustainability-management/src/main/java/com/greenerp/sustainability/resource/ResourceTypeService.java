package com.greenerp.sustainability.resource;

import com.greenerp.sustainability.common.ConflictException;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ResourceTypeService {

    private final ResourceTypeRepository repository;

    public ResourceTypeService(ResourceTypeRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<ResourceTypeDtos.Response> list() {
        return repository.findAllByOrderByCodeAsc().stream().map(ResourceTypeDtos.Response::from).toList();
    }

    @Transactional
    public ResourceTypeDtos.Response create(ResourceTypeDtos.Request request) {
        if (repository.existsByCode(request.code())) {
            throw new ConflictException("Le type de ressource « " + request.code() + " » existe déjà");
        }
        ResourceType type = new ResourceType();
        type.setCode(request.code());
        type.setName(request.name().trim());
        type.setUnit(request.unit().trim());
        return ResourceTypeDtos.Response.from(repository.save(type));
    }
}
