package com.pawcare.service;

import com.pawcare.common.BizException;
import com.pawcare.domain.DomainConstants;
import com.pawcare.domain.Pet;
import com.pawcare.domain.User;
import com.pawcare.domain.Vet;
import com.pawcare.repository.AppointmentRepository;
import com.pawcare.repository.PetRepository;
import com.pawcare.repository.UserRepository;
import com.pawcare.repository.VetRepository;
import com.pawcare.security.LoginUser;
import com.pawcare.web.Dtos;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.Period;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class PetService {
    private static final List<String> SPECIES = List.of("DOG", "CAT", "RABBIT", "BIRD", "OTHER");
    private static final List<String> GENDERS = List.of("M", "F", "U");

    private final PetRepository petRepository;
    private final UserRepository userRepository;
    private final AppointmentRepository appointmentRepository;
    private final VetRepository vetRepository;

    public PetService(PetRepository petRepository, UserRepository userRepository,
                      AppointmentRepository appointmentRepository, VetRepository vetRepository) {
        this.petRepository = petRepository;
        this.userRepository = userRepository;
        this.appointmentRepository = appointmentRepository;
        this.vetRepository = vetRepository;
    }

    public List<Dtos.PetView> list(LoginUser user) {
        List<Pet> pets;
        if (DomainConstants.Role.OWNER.equals(user.role())) {
            pets = petRepository.findByOwnerIdAndStatusOrderByIdDesc(user.id(), 1);
        } else if (DomainConstants.Role.VET.equals(user.role())) {
            // 医生只能看到自己接诊过的宠物（我的患者），避免枚举全院档案。
            Set<Long> petIds = vetRepository.findByUserId(user.id())
                    .map(vet -> Set.copyOf(appointmentRepository.findDistinctPetIdsByVetId(vet.getId())))
                    .orElse(Set.of());
            pets = petIds.isEmpty() ? List.of() : petRepository.findAllById(petIds).stream()
                    .filter(p -> p.getStatus() != null && p.getStatus() == 1)
                    .sorted((a, b) -> Long.compare(b.getId(), a.getId()))
                    .toList();
        } else {
            pets = petRepository.findByStatusOrderByIdDesc(1);
        }
        return pets.stream().map(this::toView).toList();
    }

    public Dtos.PetView detail(LoginUser user, Long id) {
        return toView(requireVisible(user, id));
    }

    @Transactional
    public Dtos.PetView create(LoginUser user, Dtos.PetRequest request) {
        requireOwner(user);
        Pet pet = new Pet();
        pet.setOwnerId(user.id());
        apply(pet, request);
        pet.setStatus(1);
        return toView(petRepository.save(pet));
    }

    @Transactional
    public Dtos.PetView update(LoginUser user, Long id, Dtos.PetRequest request) {
        Pet pet = requireOwned(user, id);
        apply(pet, request);
        return toView(petRepository.save(pet));
    }

    @Transactional
    public void remove(LoginUser user, Long id) {
        Pet pet = requireOwned(user, id);
        long active = appointmentRepository.countByPetIdAndStatusIn(pet.getId(), DomainConstants.ApptStatus.ACTIVE);
        if (active > 0) {
            throw BizException.conflict(40904, "该宠物还有未完成的预约，暂不能删除");
        }
        pet.setStatus(0);
        petRepository.save(pet);
    }

    /** 写操作（新增/修改/删除）只能由宠物主人本人执行。 */
    public Pet requireOwned(LoginUser user, Long petId) {
        Pet pet = petRepository.findById(petId)
                .filter(p -> p.getStatus() != null && p.getStatus() == 1)
                .orElseThrow(() -> BizException.notFound("宠物档案不存在"));
        if (!DomainConstants.Role.OWNER.equals(user.role())) {
            throw BizException.forbidden("只有宠物主人可以维护宠物档案");
        }
        if (!pet.getOwnerId().equals(user.id())) {
            throw BizException.forbidden("只能操作自己的宠物档案");
        }
        return pet;
    }

    /** 读操作：主人本人、管理员、以及接诊过该宠物的医生。 */
    public Pet requireVisible(LoginUser user, Long petId) {
        Pet pet = petRepository.findById(petId)
                .filter(p -> p.getStatus() != null && p.getStatus() == 1)
                .orElseThrow(() -> BizException.notFound("宠物档案不存在"));
        switch (user.role()) {
            case DomainConstants.Role.ADMIN -> {
            }
            case DomainConstants.Role.VET -> {
                Vet vet = vetRepository.findByUserId(user.id()).orElse(null);
                boolean patient = vet != null
                        && appointmentRepository.findDistinctPetIdsByVetId(vet.getId()).contains(pet.getId());
                if (!patient) {
                    throw BizException.notFound("宠物档案不存在");
                }
            }
            default -> {
                if (!pet.getOwnerId().equals(user.id())) {
                    throw BizException.forbidden("只能查看自己的宠物档案");
                }
            }
        }
        return pet;
    }

    private void requireOwner(LoginUser user) {
        if (!DomainConstants.Role.OWNER.equals(user.role())) {
            throw BizException.forbidden("只有宠物主人可以维护宠物档案");
        }
    }

    private void apply(Pet pet, Dtos.PetRequest request) {
        if (!SPECIES.contains(request.species())) {
            throw BizException.badRequest("宠物种类不合法");
        }
        if (request.gender() != null && !request.gender().isBlank() && !GENDERS.contains(request.gender())) {
            throw BizException.badRequest("性别参数不合法");
        }
        pet.setName(request.name().trim());
        pet.setSpecies(request.species());
        pet.setBreed(request.breed());
        pet.setGender(request.gender() == null || request.gender().isBlank() ? "U" : request.gender());
        pet.setBirthday(request.birthday());
        pet.setWeightKg(request.weightKg());
        pet.setSterilized(Boolean.TRUE.equals(request.sterilized()));
        pet.setAllergy(request.allergy());
        pet.setNote(request.note());
    }

    public Dtos.PetView toView(Pet pet) {
        String ownerName = userRepository.findById(pet.getOwnerId()).map(User::getNickname).orElse("—");
        Integer ageMonths = pet.getBirthday() == null ? null
                : (int) Math.max(0, Period.between(pet.getBirthday(), LocalDate.now()).toTotalMonths());
        return new Dtos.PetView(pet.getId(), pet.getOwnerId(), ownerName, pet.getName(), pet.getSpecies(),
                pet.getBreed(), pet.getGender(), pet.getBirthday(), ageMonths, pet.getWeightKg(),
                pet.getSterilized(), pet.getAllergy(), pet.getNote(),
                pet.getCreatedAt() == null ? null : pet.getCreatedAt().toLocalDate().toString());
    }
}
