package de.kirchrath.andy.shopping.inbound;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import de.kirchrath.andy.shopping.dto.LifeAreaDto;
import de.kirchrath.andy.shopping.dto.ShoppingItemCreateDto;
import de.kirchrath.andy.shopping.dto.ShoppingItemDto;
import de.kirchrath.andy.shopping.dto.ShoppingItemListDto;
import de.kirchrath.andy.shopping.dto.ShoppingItemRemovedDto;
import de.kirchrath.andy.shopping.dto.ShoppingItemStatusDto;
import de.kirchrath.andy.shopping.dto.ShoppingItemUpdateDto;
import de.kirchrath.andy.shopping.services.ShoppingItemApplicationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/shopping-items")
@Tag(name = "ShoppingItems")
public class ShoppingItemController {

    private static final String ID = "/{id}";
    private static final String AREA = "area";
    private static final String PROJECT = "project";

    private final ShoppingItemApplicationService shoppingItemApplicationService;

    public ShoppingItemController(ShoppingItemApplicationService shoppingItemApplicationService) {
        this.shoppingItemApplicationService = shoppingItemApplicationService;
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "listShoppingItems",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "400", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content)
            })
    public ShoppingItemListDto listShoppingItems(
            @RequestParam(required = false) ShoppingItemStatusDto status,
            @RequestParam(name = AREA, required = false, defaultValue = "") List<LifeAreaDto> areas,
            @RequestParam(name = PROJECT, required = false) UUID project) {
        return shoppingItemApplicationService.listShoppingItems(status, areas, project);
    }

    @GetMapping(path = "/categories", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "listShoppingItemCategories",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "400", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content)
            })
    public List<String> listShoppingItemCategories(
            @RequestParam(name = AREA, required = false, defaultValue = "") List<LifeAreaDto> areas) {
        return shoppingItemApplicationService.listCategories(areas);
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            operationId = "createShoppingItem",
            responses = {
                @ApiResponse(responseCode = "201"),
                @ApiResponse(responseCode = "400", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content)
            })
    public ShoppingItemDto createShoppingItem(@Valid @RequestBody ShoppingItemCreateDto create) {
        return shoppingItemApplicationService.createShoppingItem(create);
    }

    @PostMapping(path = "/remove-bought", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "removeBoughtShoppingItems",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "400", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content)
            })
    public ShoppingItemRemovedDto removeBoughtShoppingItems(
            @RequestParam(name = AREA, required = false, defaultValue = "") List<LifeAreaDto> areas) {
        return shoppingItemApplicationService.removeBoughtShoppingItems(areas);
    }

    @GetMapping(path = ID, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "getShoppingItem",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public ShoppingItemDto getShoppingItem(@PathVariable UUID id) {
        return shoppingItemApplicationService.getShoppingItem(id);
    }

    @PutMapping(path = ID, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "updateShoppingItem",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "400", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content),
                @ApiResponse(responseCode = "409", content = @Content)
            })
    public ShoppingItemDto updateShoppingItem(@PathVariable UUID id, @Valid @RequestBody ShoppingItemUpdateDto update) {
        return shoppingItemApplicationService.updateShoppingItem(id, update);
    }

    @PostMapping(path = ID + "/buy", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "buyShoppingItem",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public ShoppingItemDto buyShoppingItem(@PathVariable UUID id) {
        return shoppingItemApplicationService.buyShoppingItem(id);
    }

    @PostMapping(path = ID + "/reopen", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "reopenShoppingItem",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public ShoppingItemDto reopenShoppingItem(@PathVariable UUID id) {
        return shoppingItemApplicationService.reopenShoppingItem(id);
    }

    @PostMapping(path = ID + "/remove", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "removeShoppingItem",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public ShoppingItemDto removeShoppingItem(@PathVariable UUID id) {
        return shoppingItemApplicationService.removeShoppingItem(id);
    }
}
